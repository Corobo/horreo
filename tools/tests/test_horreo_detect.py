import contextlib
import io
import tomllib
import unittest

from support import REPO_ROOT, TempDirTestCase, quiet, write

import horreo_detect as hd
import horreo_manifest as hm

CATALOG = hm.load_catalog(REPO_ROOT / "catalog")
EXAMPLES = sorted(path.parent for path in (REPO_ROOT / "examples").glob("*/horreo.toml"))


def pom(boot="4.2.0", java="25", dependencies=(), plugins=()):
    deps = "".join(f"<dependency><artifactId>{name}</artifactId></dependency>" for name in dependencies)
    plugs = "".join(f"<plugin><artifactId>{name}</artifactId></plugin>" for name in plugins)
    return f"""
        <project xmlns="http://maven.apache.org/POM/4.0.0">
            <parent>
                <groupId>org.springframework.boot</groupId>
                <artifactId>spring-boot-starter-parent</artifactId>
                <version>{boot}</version>
            </parent>
            <groupId>com.acme</groupId>
            <artifactId>orders-service</artifactId>
            <properties><java.version>{java}</java.version></properties>
            <dependencies>{deps}</dependencies>
            <build><plugins>{plugs}</plugins></build>
        </project>
    """


def normalised(manifest: dict) -> dict:
    """Comparable form: modules sorted, and without the release that wrote it."""
    manifest = dict(manifest)
    manifest.pop("horreo-version", None)
    manifest["modules"] = sorted(manifest.get("modules", []), key=lambda module: module["name"])
    return manifest


class ExamplesTest(unittest.TestCase):
    """Every verified example, read without its manifest, gives that manifest back."""

    def test_examples_found(self):
        self.assertEqual(len(EXAMPLES), 7)

    def test_proposal_reproduces_the_manifest(self):
        for example in EXAMPLES:
            with self.subTest(example=example.name):
                report = hd.detect(example, CATALOG)
                self.assertEqual(hd.describable(report), [])
                proposed = tomllib.loads(hd.to_toml(report, CATALOG))
                recorded = tomllib.loads((example / "horreo.toml").read_text(encoding="utf-8"))
                self.assertEqual(normalised(proposed), normalised(recorded))
                self.assertEqual(hm.validate_manifest(proposed, CATALOG), [])

    def test_proposal_records_this_release(self):
        for example in EXAMPLES:
            with self.subTest(example=example.name):
                proposed = tomllib.loads(hd.to_toml(hd.detect(example, CATALOG), CATALOG))
                self.assertEqual(proposed["horreo-version"], hm.HORREO_VERSION)

    def test_examples_have_no_drift(self):
        for example in EXAMPLES:
            with self.subTest(example=example.name):
                recorded = tomllib.loads((example / "horreo.toml").read_text(encoding="utf-8"))
                self.assertEqual(hd.drift(recorded, hd.detect(example, CATALOG), CATALOG), [])

    def test_examples_have_architecture_tests(self):
        for example in EXAMPLES:
            with self.subTest(example=example.name):
                self.assertTrue(hd.detect(example, CATALOG)["architecture-tests"])


class DetectTest(TempDirTestCase):
    def project(self, pom_text=None, classes=(), files=()):
        write(self.tmp / "pom.xml", pom_text or pom())
        write(
            self.tmp / "src/main/java/com/acme/orders/Application.java",
            "package com.acme.orders;\n@SpringBootApplication\nclass Application {}\n",
        )
        for name in classes:
            package, _, simple = name.rpartition(".")
            path = self.tmp / "src/main/java" / package.replace(".", "/") / f"{simple}.java"
            write(path, f"package {package};\nclass {simple} {{}}\n")
        for path, text in files:
            write(self.tmp / path, text)
        return hd.detect(self.tmp, CATALOG)

    def test_old_stack_is_a_blocker_that_names_the_upgrade(self):
        report = self.project(pom(boot="1.5.22.RELEASE", java="1.8"))
        self.assertEqual(len(report["blockers"]), 2)
        self.assertTrue(all("upgrade-java-spring-boot" in line for line in report["blockers"]))
        self.assertEqual(report["stack"]["java"], 8)

    def test_without_pom_nothing_is_detected(self):
        report = hd.detect(self.tmp, CATALOG)
        self.assertIn("no pom.xml", report["blockers"][0])

    def test_clean_naming_is_recognised(self):
        report = self.project(classes=("com.acme.orders.entity.Order", "com.acme.orders.usecase.boundary.in.PlaceOrder"))
        self.assertEqual(report["architecture"], {"base": "hexagonal", "naming": "clean"})

    def test_unknown_layout_cannot_be_described(self):
        report = self.project(classes=("com.acme.orders.product.Product", "com.acme.orders.web.ProductController"))
        self.assertEqual(report["architecture"], {})
        self.assertTrue(any("base could not be recognised" in r for r in hd.describable(report)))
        self.assertIn("product, web", report["uncertain"][0])

    def test_jpa_without_flyway_is_partial(self):
        report = self.project(
            pom(dependencies=("spring-boot-starter-data-jpa", "h2")),
            classes=("com.acme.orders.service.OrderService", "com.acme.orders.repository.OrderRepository"),
        )
        self.assertNotIn("persistence", report["addons"])
        self.assertIn("Flyway", report["partial"]["persistence"])

    def test_options_take_catalog_defaults(self):
        report = self.project(
            pom(dependencies=("spring-boot-starter-flyway", "postgresql", "shedlock-spring")),
            classes=("com.acme.orders.service.OrderService", "com.acme.orders.model.Order"),
            files=(("src/main/resources/db/migration/V1__init.sql", "select 1;\n"),),
        )
        self.assertEqual(report["addons"]["persistence"], {"database": "postgresql", "migrations": "flyway"})
        self.assertEqual(report["addons"]["scheduled-jobs"], {"lock": "shedlock"})

    def test_event_store_classes_are_the_event_sourcing_fingerprint(self):
        report = self.project(
            classes=(
                "com.acme.orders.domain.Order",
                "com.acme.orders.application.port.in.PlaceOrderUseCase",
                "com.acme.orders.infrastructure.adapter.out.eventstore.EventStore",
                "com.acme.orders.infrastructure.adapter.out.eventstore.StoredEvent",
            )
        )
        self.assertEqual(report["addons"]["event-sourcing"], {})
        self.assertNotIn("event-sourcing", report["partial"])

    def test_a_saga_class_in_the_domain_is_the_saga_fingerprint(self):
        report = self.project(
            classes=(
                "com.acme.orders.domain.OrderFulfilmentSaga",
                "com.acme.orders.application.port.in.PlaceOrderUseCase",
            )
        )
        self.assertEqual(report["addons"]["saga"], {})

    def test_a_saga_class_outside_the_domain_is_not_a_saga(self):
        report = self.project(
            classes=(
                "com.acme.orders.domain.Order",
                "com.acme.orders.application.port.in.PlaceOrderUseCase",
                "com.acme.orders.infrastructure.config.SagaConfiguration",
                "com.acme.orders.infrastructure.adapter.in.messaging.LegacySaga",
            )
        )
        self.assertNotIn("saga", report["addons"])

    def test_an_event_store_outside_hexagonal_is_partial(self):
        report = self.project(
            classes=(
                "com.acme.orders.service.OrderService",
                "com.acme.orders.repository.OrderRepository",
                "com.acme.orders.repository.EventStore",
                "com.acme.orders.repository.StoredEvent",
            )
        )
        self.assertNotIn("event-sourcing", report["addons"])
        self.assertIn("hexagonal", report["partial"]["event-sourcing"])

    def test_axon_is_partial_event_sourcing(self):
        report = self.project(
            pom(dependencies=("axon-spring-boot-starter",)),
            classes=("com.acme.orders.domain.Order", "com.acme.orders.application.port.in.PlaceOrderUseCase"),
        )
        self.assertNotIn("event-sourcing", report["addons"])
        self.assertIn("Axon", report["partial"]["event-sourcing"])

    def test_vertical_slice_cqrs_by_handler_names(self):
        report = self.project(classes=("com.acme.orders.features.placeorder.PlaceOrderCommandHandler",))
        self.assertEqual(report["architecture"], {"base": "vertical-slice"})
        self.assertIn("cqrs", report["addons"])


class DriftTest(TempDirTestCase):
    def setUp(self):
        super().setUp()
        write(self.tmp / "pom.xml", pom(dependencies=("spring-boot-starter-opentelemetry",)))
        for path, text in (
            ("Application.java", "package com.acme.orders;\n@SpringBootApplication\nclass Application {}\n"),
            ("service/OrderService.java", "package com.acme.orders.service;\nclass OrderService {}\n"),
            ("model/Order.java", "package com.acme.orders.model;\nclass Order {}\n"),
            ("util/Strings.java", "package com.acme.orders.util;\nclass Strings {}\n"),
        ):
            write(self.tmp / "src/main/java/com/acme/orders" / path, text)
        self.manifest = {
            "architecture": {"base": "hexagonal", "naming": "ports-and-adapters"},
            "addons": {"persistence": {"database": "postgresql", "migrations": "flyway"}},
        }

    def test_every_kind_of_drift_is_reported(self):
        lines = hd.drift(self.manifest, hd.detect(self.tmp, CATALOG), CATALOG)
        self.assertTrue(any(line.startswith("architecture.base:") and "layered" in line for line in lines))
        self.assertTrue(any(line.startswith("stray packages") and "util" in line for line in lines))
        self.assertTrue(any(line.startswith("addons.persistence: recorded") for line in lines))
        self.assertTrue(any(line.startswith("addons.observability: in the code") for line in lines))

    def test_unrecorded_add_on_lists_its_options(self):
        example = REPO_ROOT / "examples/java-vertical-slice-inventory"
        manifest = tomllib.loads((example / "horreo.toml").read_text(encoding="utf-8"))
        del manifest["addons"]["messaging-consumer"]
        lines = hd.drift(manifest, hd.detect(example, CATALOG), CATALOG)
        self.assertEqual(len(lines), 1)
        self.assertTrue(lines[0].endswith("options: --set broker=kafka --set idempotency=inbox"))

    def test_naming_module_and_option_drift(self):
        shop = REPO_ROOT / "examples/java-modular-monolith-shop"
        report = hd.detect(shop, CATALOG)
        manifest = tomllib.loads((shop / "horreo.toml").read_text(encoding="utf-8"))
        manifest["modules"] = [
            {"name": "orders", "base": "hexagonal", "naming": "clean"},
            {"name": "inventory", "base": "layered"},
            {"name": "shipping", "base": "hexagonal"},
        ]
        manifest["addons"]["auth"] = {"provider": "other"}
        lines = hd.drift(manifest, report, CATALOG)
        self.assertIn("modules.shipping: in the manifest, but there is no package shipping", lines)
        self.assertIn("modules.payments: package payments is not a module in the manifest", lines)
        self.assertTrue(any(line.startswith("modules.orders.naming: the manifest says clean") for line in lines))
        self.assertTrue(any(line.startswith("modules.inventory.base: the manifest says layered") for line in lines))
        self.assertIn("addons.auth.provider: the manifest says 'other', the code uses 'keycloak'", lines)

    def test_project_naming_drift(self):
        orders = REPO_ROOT / "examples/java-hexagonal-orders"
        manifest = tomllib.loads((orders / "horreo.toml").read_text(encoding="utf-8"))
        manifest["architecture"]["naming"] = "onion"
        lines = hd.drift(manifest, hd.detect(orders, CATALOG), CATALOG)
        self.assertTrue(any(line.startswith("architecture.naming: the manifest says onion") for line in lines))

    def test_dead_letter_recoverer_is_not_a_publisher(self):
        report = hd.detect(REPO_ROOT / "examples/java-vertical-slice-inventory", CATALOG)
        self.assertNotIn("messaging-publisher", report["partial"])

    def test_command_exits_1_on_drift(self):
        write(self.tmp / "horreo.toml", '[architecture]\nbase = "layered"\n')
        self.assertEqual(quiet(hd.main, ["drift", "--root", str(self.tmp), "--catalog", str(REPO_ROOT / "catalog")]), 1)

    def test_stray_packages_follow_the_base_the_manifest_records(self):
        root = self.tmp / "legacy"
        write(root / "pom.xml", pom())
        for path, text in (
            ("Application.java", "package com.acme.orders;\n@SpringBootApplication\nclass Application {}\n"),
            ("product/Product.java", "package com.acme.orders.product;\nclass Product {}\n"),
            ("web/ProductController.java", "package com.acme.orders.web;\nclass ProductController {}\n"),
        ):
            write(root / "src/main/java/com/acme/orders" / path, text)
        lines = hd.drift({"architecture": {"base": "layered"}}, hd.detect(root, CATALOG), CATALOG)
        self.assertIn("stray packages in the project: product, web (not part of the base)", lines)

    def test_the_messaging_package_of_a_layered_project_is_not_stray(self):
        root = self.tmp / "catalog"
        write(root / "pom.xml", pom())
        for path, text in (
            ("Application.java", "package com.acme.orders;\n@SpringBootApplication\nclass Application {}\n"),
            ("service/ProductService.java", "package com.acme.orders.service;\nclass ProductService {}\n"),
            ("model/Product.java", "package com.acme.orders.model;\nclass Product {}\n"),
            ("messaging/EventEnvelope.java", "package com.acme.orders.messaging;\nrecord EventEnvelope() {}\n"),
            ("messaging/outbox/Outbox.java", "package com.acme.orders.messaging.outbox;\nclass Outbox {}\n"),
        ):
            write(root / "src/main/java/com/acme/orders" / path, text)
        lines = hd.drift({"architecture": {"base": "layered"}}, hd.detect(root, CATALOG), CATALOG)
        self.assertFalse([line for line in lines if line.startswith("stray packages")])

    def test_the_scheduling_package_of_a_layered_base_is_not_stray(self):
        root = self.tmp / "catalog"
        write(root / "pom.xml", pom())
        for path, text in (
            ("Application.java", "package com.acme.orders;\n@SpringBootApplication\nclass Application {}\n"),
            ("service/ProductService.java", "package com.acme.orders.service;\nclass ProductService {}\n"),
            ("model/Product.java", "package com.acme.orders.model;\nclass Product {}\n"),
            ("scheduling/PurgeJob.java", "package com.acme.orders.scheduling;\nclass PurgeJob {}\n"),
        ):
            write(root / "src/main/java/com/acme/orders" / path, text)
        lines = hd.drift({"architecture": {"base": "layered"}}, hd.detect(root, CATALOG), CATALOG)
        self.assertFalse([line for line in lines if line.startswith("stray packages")])

    def test_the_client_package_of_a_layered_base_is_not_stray(self):
        root = self.tmp / "catalog"
        write(root / "pom.xml", pom())
        for path, text in (
            ("Application.java", "package com.acme.orders;\n@SpringBootApplication\nclass Application {}\n"),
            ("service/ProductService.java", "package com.acme.orders.service;\nclass ProductService {}\n"),
            ("model/Product.java", "package com.acme.orders.model;\nclass Product {}\n"),
            ("client/LoyaltyClient.java", "package com.acme.orders.client;\nclass LoyaltyClient {}\n"),
        ):
            write(root / "src/main/java/com/acme/orders" / path, text)
        lines = hd.drift({"architecture": {"base": "layered"}}, hd.detect(root, CATALOG), CATALOG)
        self.assertFalse([line for line in lines if line.startswith("stray packages")])

    def test_propose_takes_the_base_from_the_user(self):
        root = self.tmp / "legacy"
        write(root / "pom.xml", pom())
        write(root / "src/main/java/com/acme/orders/Application.java",
              "package com.acme.orders;\n@SpringBootApplication\nclass Application {}\n")
        write(root / "src/main/java/com/acme/orders/web/Thing.java", "package com.acme.orders.web;\nclass Thing {}\n")
        catalog = str(REPO_ROOT / "catalog")
        self.assertEqual(quiet(hd.main, ["propose", "--root", str(root), "--catalog", catalog]), 1)
        self.assertEqual(quiet(hd.main, ["propose", "--root", str(root), "--catalog", catalog, "--base", "layered"]), 0)
        report = hd.detect(root, CATALOG)
        report["architecture"] = {"base": "layered"}
        proposed = tomllib.loads(hd.to_toml(report, CATALOG))
        self.assertEqual(hm.validate_manifest(proposed, CATALOG), [])

    def test_propose_exits_0_and_validates(self):
        code = quiet(hd.main, ["propose", "--root", str(self.tmp), "--catalog", str(REPO_ROOT / "catalog")])
        self.assertEqual(code, 0)


if __name__ == "__main__":
    unittest.main()


def parent_pom(group="com.acme", artifact="shop-parent", boot="4.2.0", java="25", managed=(), dependencies=()):
    managed_deps = "".join(
        f"<dependency><groupId>x</groupId><artifactId>{name}</artifactId><version>1</version></dependency>"
        for name in managed
    )
    deps = "".join(f"<dependency><artifactId>{name}</artifactId></dependency>" for name in dependencies)
    return f"""
        <project xmlns="http://maven.apache.org/POM/4.0.0">
            <parent>
                <groupId>org.springframework.boot</groupId>
                <artifactId>spring-boot-starter-parent</artifactId>
                <version>{boot}</version>
                <relativePath/>
            </parent>
            <groupId>{group}</groupId>
            <artifactId>{artifact}</artifactId>
            <packaging>pom</packaging>
            <properties><java.version>{java}</java.version><archunit.version>1.5.1</archunit.version></properties>
            <dependencyManagement><dependencies>{managed_deps}</dependencies></dependencyManagement>
            <dependencies>{deps}</dependencies>
        </project>
    """


def child_pom(relative_path="<relativePath>../../pom.xml</relativePath>", parent_artifact="shop-parent", java=None):
    properties = f"<properties><java.version>{java}</java.version></properties>" if java else ""
    return f"""
        <project xmlns="http://maven.apache.org/POM/4.0.0">
            <parent>
                <groupId>com.acme</groupId>
                <artifactId>{parent_artifact}</artifactId>
                <version>0.1.0-SNAPSHOT</version>
                {relative_path}
            </parent>
            <artifactId>orders-service</artifactId>
            {properties}
            <dependencies>
                <dependency><artifactId>spring-boot-starter-data-jpa</artifactId></dependency>
                <dependency><artifactId>flyway-core</artifactId></dependency>
            </dependencies>
        </project>
    """


class LocalParentTest(TempDirTestCase):
    """A service whose pom.xml inherits from a parent POM at the repository root."""

    def setUp(self):
        super().setUp()
        self.service = self.tmp / "services/orders-service"
        write(
            self.service / "src/main/java/com/acme/orders/Application.java",
            "package com.acme.orders;\n@SpringBootApplication\nclass Application {}\n",
        )

    def detect(self, child=None, parent=None):
        if parent is not None:
            write(self.tmp / "pom.xml", parent)
        write(self.service / "pom.xml", child or child_pom())
        return hd.detect(self.service, CATALOG)

    def test_boot_and_java_come_from_the_parent(self):
        report = self.detect(parent=parent_pom())
        self.assertEqual(report["blockers"], [])
        self.assertEqual(report["spring-boot"], "4.2.0")
        self.assertEqual(report["stack"]["java"], 25)
        self.assertEqual(report["project"]["group"], "com.acme")

    def test_the_child_property_wins(self):
        report = self.detect(child=child_pom(java="17"), parent=parent_pom())
        self.assertEqual(report["stack"]["java"], 17)

    def test_managed_versions_are_not_dependencies(self):
        report = self.detect(parent=parent_pom(managed=("shedlock-spring", "archunit-junit5")))
        self.assertNotIn("shedlock-spring", hd.Project(self.service).dependencies)
        self.assertNotIn("scheduled-jobs", report["addons"])

    def test_inherited_dependencies_count(self):
        self.detect(parent=parent_pom(dependencies=("spring-boot-starter-opentelemetry",)))
        self.assertIn("spring-boot-starter-opentelemetry", hd.Project(self.service).dependencies)

    def test_default_relative_path_is_the_folder_above(self):
        write(self.tmp / "services/pom.xml", parent_pom())
        report = self.detect(child=child_pom(relative_path=""))
        self.assertEqual(report["blockers"], [])

    def test_a_relative_path_to_a_folder_reads_its_pom(self):
        report = self.detect(child=child_pom(relative_path="<relativePath>../..</relativePath>"), parent=parent_pom())
        self.assertEqual(report["blockers"], [])

    def test_two_local_parents_are_followed(self):
        write(self.tmp / "pom.xml", parent_pom(artifact="company-parent"))
        write(
            self.tmp / "services/pom.xml",
            child_pom(relative_path="", parent_artifact="company-parent")
            .replace("<artifactId>orders-service</artifactId>", "<groupId>com.acme</groupId><artifactId>shop-parent</artifactId>")
            .replace("<dependencies>", "<properties><java.version>25</java.version></properties><dependencies>", 1),
        )
        report = self.detect(child=child_pom(relative_path=""))
        self.assertEqual(report["blockers"], [])
        self.assertEqual(report["spring-boot"], "4.2.0")

    def test_a_parent_not_on_disk_is_a_blocker(self):
        report = self.detect()
        self.assertEqual(len([b for b in report["blockers"] if "not on disk" in b]), 1)
        self.assertIsNone(report["spring-boot"])

    def test_a_cycle_of_parents_is_a_blocker_not_a_missing_parent(self):
        cycle = (
            parent_pom()
            .replace("org.springframework.boot", "com.acme", 1)
            .replace("spring-boot-starter-parent", "company-parent")
            .replace("<relativePath/>", "<relativePath>services/pom.xml</relativePath>")
        )
        write(
            self.tmp / "services/pom.xml",
            child_pom(relative_path="", parent_artifact="shop-parent")
            .replace("<artifactId>orders-service</artifactId>", "<groupId>com.acme</groupId><artifactId>company-parent</artifactId>"),
        )
        report = self.detect(parent=cycle)
        self.assertEqual(len([b for b in report["blockers"] if "a cycle" in b]), 1)
        self.assertFalse(any("not on disk" in b for b in report["blockers"]))

    def test_a_parent_naming_itself_is_a_cycle(self):
        itself = parent_pom().replace("org.springframework.boot", "com.acme", 1).replace(
            "spring-boot-starter-parent", "shop-parent"
        ).replace("<relativePath/>", "<relativePath>pom.xml</relativePath>")
        report = self.detect(parent=itself)
        self.assertTrue(any("a cycle" in b for b in report["blockers"]))

    def test_a_malformed_parent_is_a_blocker_not_a_traceback(self):
        report = self.detect(parent="<project xmlns=\"http://maven.apache.org/POM/4.0.0\"><parent>")
        self.assertEqual(len([b for b in report["blockers"] if "is not valid XML" in b]), 1)
        self.assertIsNone(report["spring-boot"])

    def test_a_different_pom_at_the_path_is_a_blocker(self):
        report = self.detect(parent=parent_pom(artifact="other-parent"))
        self.assertTrue(any("is not the pom.xml at" in b for b in report["blockers"]))

    def test_an_empty_relative_path_is_not_read(self):
        report = self.detect(child=child_pom(relative_path="<relativePath/>"), parent=parent_pom())
        self.assertTrue(any("empty relativePath" in b for b in report["blockers"]))

    def test_a_parent_without_boot_is_a_blocker(self):
        parent = parent_pom().replace("spring-boot-starter-parent", "something-else")
        report = self.detect(parent=parent.replace("<relativePath/>", "<relativePath>missing.xml</relativePath>"))
        self.assertTrue(any("not on disk" in b for b in report["blockers"]))

    def test_drift_of_a_child_service(self):
        report = self.detect(parent=parent_pom())
        manifest = {"architecture": {"base": "layered"}, "addons": {}}
        self.assertEqual(report["blockers"], [])
        self.assertEqual(report["partial"]["persistence"], "data access (spring-boot-starter-data-jpa) without the PostgreSQL driver, src/main/resources/db/migration")
        self.assertEqual(
            hd.drift(manifest, report, CATALOG), ["architecture.base: the manifest says layered, the packages match no base"]
        )


class DefaultRootTest(TempDirTestCase):
    """Without --root, the project is the folder of the nearest manifest."""

    def setUp(self):
        super().setUp()
        (self.tmp / ".git").mkdir()
        for name in ("orders-service", "stock-service"):
            write(self.tmp / f"services/{name}/pom.xml", pom())
            write(self.tmp / f"services/{name}/horreo.toml", "schema = 1\n")

    def run_in(self, directory, *argv):
        out, err = io.StringIO(), io.StringIO()
        with contextlib.chdir(directory), contextlib.redirect_stdout(out), contextlib.redirect_stderr(err):
            code = hd.main([*argv, "--catalog", str(REPO_ROOT / "catalog")])
        return code, out.getvalue(), err.getvalue()

    def test_from_inside_a_service(self):
        (self.tmp / "services/orders-service/src/main").mkdir(parents=True)
        code, out, err = self.run_in(self.tmp / "services/orders-service/src/main", "detect")
        self.assertEqual(code, 0)
        self.assertIn("using ../..", err)
        self.assertNotIn("no pom.xml", out)

    def test_from_the_repository_root_lists_the_services(self):
        code, out, err = self.run_in(self.tmp, "detect")
        self.assertEqual((code, out), (2, ""))
        self.assertIn("services/orders-service/horreo.toml", err)
        self.assertIn("--root", err)

    def test_without_any_manifest_the_current_folder_is_the_project(self):
        empty = self.tmp / "other"
        empty.mkdir()
        code, out, _ = self.run_in(empty, "detect")
        self.assertEqual(code, 0)
        self.assertIn("no pom.xml", out)

    def test_without_git_a_manifest_above_is_not_used(self):
        (self.tmp / ".git").rmdir()
        inside = self.tmp / "services/orders-service/src"
        inside.mkdir(parents=True)
        code, out, err = self.run_in(inside, "detect")
        self.assertEqual(code, 0)
        self.assertNotIn("using", err)
        self.assertIn("no pom.xml", out)
