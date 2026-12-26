import contextlib
import io
import tomllib
import unittest
from pathlib import Path

from support import REPO_ROOT, TempDirTestCase, write

import horreo_manifest as hm

BASES = """
    schema = 1

    [languages.java]
    status = "stable"
    frameworks = ["spring-boot"]
    builds = ["maven"]
    version_key = "java"
    versions = [25]

    [languages.java.components]
    spring-boot = { row = "Spring Boot", major = 4 }
    postgres = { row = "postgres" }

    [bases.layered]
    status = "stable"
    languages = ["java"]

    [bases.hexagonal]
    status = "stable"
    languages = ["java"]
    namings = ["ports-and-adapters", "clean"]
    default_naming = "ports-and-adapters"

    [bases.modular-monolith]
    status = "stable"
    languages = ["java"]
    module_bases = ["layered", "hexagonal"]

    [bases.future]
    status = "planned"
    languages = ["java"]
"""

ADDONS = """
    schema = 1

    [addons.rest-api]
    status = "stable"
    requires = []
    conflicts = []
    supported_bases = ["layered", "hexagonal", "modular-monolith"]
    supported_languages = ["java"]

    [addons.persistence]
    status = "stable"
    requires = []
    conflicts = []
    supported_bases = ["layered", "hexagonal", "modular-monolith"]
    supported_languages = ["java"]

    [addons.persistence.options.database]
    values = ["postgresql"]
    default = "postgresql"

    [addons.publisher]
    status = "stable"
    requires = ["persistence"]
    conflicts = []
    supported_bases = ["layered", "hexagonal", "modular-monolith"]
    supported_languages = ["java"]

    [addons.publisher.options.broker]
    values = ["kafka", "rabbitmq"]

    [addons.publisher.options.outbox]
    type = "boolean"
    default = true

    [addons.publisher.options.event-type]
    type = "string"
    format = "event-type"
    default = "{base-package}.{event-name}.v{major}"

    [addons.cqrs]
    status = "stable"
    requires = []
    conflicts = ["active-record"]
    supported_bases = ["hexagonal"]
    supported_languages = ["java"]

    [addons.active-record]
    status = "stable"
    requires = []
    conflicts = []
    supported_bases = ["layered", "hexagonal"]
    supported_languages = ["java"]

    [addons.later]
    status = "planned"
    requires = []
    conflicts = []
    supported_bases = ["hexagonal"]
    supported_languages = ["java"]
"""

MANIFEST = """
    # Orders service
    schema = 1

    [project]
    name = "orders-service"
    group = "com.acme"
    base-package = "com.acme.orders"

    [stack]
    language = "java"
    java = 25
    framework = "spring-boot"
    build = "maven"

    [architecture]
    base = "hexagonal"
    naming = "clean"

    [addons.persistence]
    database = "postgresql"

    [addons.publisher]
    broker = "kafka"
"""


class ManifestTestCase(TempDirTestCase):
    def setUp(self):
        super().setUp()
        self.catalog_dir = self.tmp / "catalog"
        write(self.catalog_dir / "bases.toml", BASES)
        write(self.catalog_dir / "addons.toml", ADDONS)
        self.catalog = hm.load_catalog(self.catalog_dir)
        self.manifest_path = write(self.tmp / "horreo.toml", MANIFEST)

    def manifest(self) -> dict:
        return tomllib.loads(self.manifest_path.read_text(encoding="utf-8"))

    def errors(self, data: dict) -> str:
        return "\n".join(hm.validate_manifest(data, self.catalog))

    def run_cli(self, *argv: str) -> tuple[int, str, str]:
        out, err = io.StringIO(), io.StringIO()
        with contextlib.redirect_stdout(out), contextlib.redirect_stderr(err):
            code = hm.main([*argv])
        return code, out.getvalue(), err.getvalue()


class ValidateManifestTest(ManifestTestCase):
    def test_valid_manifest_has_no_errors(self):
        self.assertEqual(hm.validate_manifest(self.manifest(), self.catalog), [])

    def test_unsupported_schema(self):
        data = self.manifest()
        data["schema"] = 2
        self.assertIn("schema: 2 is not supported", self.errors(data))

    def test_unknown_top_level_key(self):
        data = self.manifest()
        data["extras"] = {}
        self.assertIn("unknown key 'extras'", self.errors(data))

    def test_project_fields_are_checked(self):
        data = self.manifest()
        data["project"]["name"] = "Orders Service"
        data["project"]["base-package"] = "com.Acme"
        del data["project"]["group"]
        errors = self.errors(data)
        self.assertIn("[project].name", errors)
        self.assertIn("[project].base-package", errors)
        self.assertIn("[project].group: missing", errors)

    def test_base_package_with_a_reserved_word_is_refused(self):
        for package, word in (
            ("com.acme.case", "case"),
            ("com.import.orders", "import"),
            ("new.acme", "new"),
            ("com.acme.true", "true"),
            ("com._.orders", "_"),
        ):
            with self.subTest(package=package):
                data = self.manifest()
                data["project"]["base-package"] = package
                errors = hm.validate_manifest(data, self.catalog)
                self.assertEqual(len(errors), 1, errors)
                self.assertIn(f"[project].base-package: '{package}' is not valid ('{word}' is a reserved", errors[0])
                self.assertIn("use another name", errors[0])

    def test_base_package_with_a_word_java_accepts_is_valid(self):
        # Contextual keywords, and names that only contain a reserved word.
        for package in ("com.acme.record", "com.var.module", "com.acme.cases", "com.acme.new_orders", "com.acme._new"):
            with self.subTest(package=package):
                data = self.manifest()
                data["project"]["base-package"] = package
                self.assertEqual(self.errors(data), "")

    def test_the_reserved_words_are_the_ones_javac_refuses(self):
        # JLS SE 25, 3.9, with the three literals; each one was tried with javac 25 as a segment of a package.
        expected = """
            _ abstract assert boolean break byte case catch char class const continue default do double else enum
            extends false final finally float for goto if implements import instanceof int interface long native new
            null package private protected public return short static strictfp super switch synchronized this throw
            throws transient true try void volatile while
        """.split()
        self.assertEqual(sorted(hm.JAVA_RESERVED_WORDS), sorted(expected))

    def test_reserved_words_are_refused_only_in_packages(self):
        data = self.manifest()
        data["project"].update(name="case", group="com.package")
        self.assertEqual(self.errors(data), "")

    def test_stack_is_checked_against_the_language(self):
        data = self.manifest()
        data["stack"].update({"java": 17, "build": "gradle"})
        errors = self.errors(data)
        self.assertIn("[stack].java: 17 is not supported", errors)
        self.assertIn("[stack].build: 'gradle' is not supported", errors)

    def test_unknown_language(self):
        data = self.manifest()
        data["stack"]["language"] = "cobol"
        self.assertIn("unknown language 'cobol'", self.errors(data))

    def test_event_type_formats(self):
        data = self.manifest()
        for value in (
            "{base-package}.{event-name}.v{major}",
            "{service}.{aggregate}.{change}.v{major}",
            "com.acme/{event-name}:{major}",
        ):
            data["addons"]["publisher"]["event-type"] = value
            self.assertEqual(self.errors(data), "", value)
        for value, problem in (
            ("{base-package}.{event-name}", "needs {major}"),
            ("{service}.v{major}", "needs {event-name}"),
            ("{service}.{change}.v{major}", "needs {event-name}"),
            ("{servicio}.{event-name}.v{major}", "unknown placeholder {servicio}"),
            ("{event-name} v{major}", "only letters"),
            ("orders.#.{event-name}.v{major}", "only letters"),
            ("{event-name}.v{major}}", "only letters"),
            ("{event-name}.v{major}\n", "only letters"),
            (3, "is not a string"),
        ):
            data["addons"]["publisher"]["event-type"] = value
            self.assertIn(problem, self.errors(data), value)

    def test_add_addon_records_an_event_type(self):
        text = MANIFEST.split("    [addons.publisher]")[0]
        write(self.manifest_path, text)
        value = "{service}.{aggregate}.{change}.v{major}"
        argv = ("add-addon", "publisher", "--set", "broker=kafka", "--set", f"event-type={value}")
        code, _, err = self.run_cli(*argv, "--manifest", str(self.manifest_path), "--catalog", str(self.catalog_dir))
        self.assertEqual(code, 0, err)
        self.assertEqual(self.manifest()["addons"]["publisher"], {"broker": "kafka", "event-type": value})

    def test_versions_are_optional_and_exact(self):
        data = self.manifest()
        for value in ("17.8-alpine", "4.4.1", "25.0.5.1_2-jre-alpine", "12.0"):
            data["versions"] = {"postgres": value}
            self.assertEqual(self.errors(data), "", value)
        for value in ("latest", "17", "17.x", "17.12.x", "17.12-latest", "[17.1,18)", "^17.1", "17.8 ", "17.8\n", "", 17.8):
            data["versions"] = {"postgres": value}
            self.assertIn("[versions].postgres", self.errors(data), value)

    def test_versions_only_for_known_components(self):
        data = self.manifest()
        data["versions"] = {"postgresql": "17.8"}
        self.assertIn("[versions]: unknown key 'postgresql' (allowed: spring-boot, postgres)", self.errors(data))
        data["versions"] = "17.8"
        self.assertIn("[versions]: must be a table", self.errors(data))

    def test_versions_keep_the_supported_major(self):
        data = self.manifest()
        data["versions"] = {"spring-boot": "4.2.1"}
        self.assertEqual(self.errors(data), "")
        for value in ("3.5.16", "40.1.0"):
            data["versions"] = {"spring-boot": value}
            self.assertIn("written for 4.x", self.errors(data), value)

    def test_get_reads_a_chosen_version(self):
        path = str(self.manifest_path)
        self.assertEqual(self.run_cli("get", "versions.postgres", "--manifest", path)[0], 1)
        write(self.manifest_path, MANIFEST + '\n    [versions]\n    postgres = "17.8-alpine"\n')
        code, out, _ = self.run_cli("get", "versions.postgres", "--manifest", path)
        self.assertEqual((code, out), (0, "17.8-alpine\n"))

    def test_unknown_base(self):
        data = self.manifest()
        data["architecture"] = {"base": "spaghetti"}
        self.assertIn("unknown base 'spaghetti'", self.errors(data))

    def test_planned_base_is_rejected(self):
        data = self.manifest()
        data["architecture"] = {"base": "future"}
        self.assertIn("base 'future' is planned and not available yet", self.errors(data))

    def test_naming_must_belong_to_the_base(self):
        data = self.manifest()
        data["architecture"]["naming"] = "onion"
        self.assertIn("'onion' is not valid for 'hexagonal'", self.errors(data))

    def test_naming_is_optional(self):
        data = self.manifest()
        del data["architecture"]["naming"]
        self.assertEqual(self.errors(data), "")

    def test_naming_rejected_on_a_base_without_variants(self):
        data = self.manifest()
        data["architecture"] = {"base": "layered", "naming": "clean"}
        self.assertIn("base 'layered' has no naming variants", self.errors(data))

    def test_modules_only_allowed_on_a_modular_base(self):
        data = self.manifest()
        data["modules"] = [{"name": "orders", "base": "hexagonal"}]
        self.assertIn("only allowed when the base is modular", self.errors(data))

    def test_modular_base_needs_modules(self):
        data = self.manifest()
        data["architecture"] = {"base": "modular-monolith"}
        self.assertIn("needs at least one module", self.errors(data))

    def test_modules_are_checked(self):
        data = self.manifest()
        data["architecture"] = {"base": "modular-monolith"}
        data["modules"] = [
            {"name": "orders", "base": "hexagonal", "naming": "clean"},
            {"name": "orders", "base": "layered"},
            {"name": "Pay-ments", "base": "modular-monolith"},
        ]
        errors = self.errors(data)
        self.assertIn("duplicate module 'orders'", errors)
        self.assertIn("'Pay-ments' is not valid", errors)
        self.assertIn("'modular-monolith' is not valid for a module", errors)

    def test_module_named_with_a_reserved_word_is_refused(self):
        data = self.manifest()
        data["architecture"] = {"base": "modular-monolith"}
        data["modules"] = [
            {"name": "package", "base": "hexagonal"},
            {"name": "record", "base": "layered"},
        ]
        errors = hm.validate_manifest(data, self.catalog)
        self.assertEqual(len(errors), 1, errors)
        self.assertIn("[[modules]][0].name: 'package' is not valid ('package' is a reserved word", errors[0])

    def test_valid_modular_manifest(self):
        data = self.manifest()
        data["architecture"] = {"base": "modular-monolith"}
        data["modules"] = [{"name": "orders", "base": "hexagonal"}, {"name": "payments", "base": "layered"}]
        self.assertEqual(self.errors(data), "")

    def test_unknown_and_planned_addons(self):
        data = self.manifest()
        data["addons"].update({"teleport": {}, "later": {}})
        errors = self.errors(data)
        self.assertIn("unknown add-on 'teleport'", errors)
        self.assertIn("add-on 'later' is planned", errors)

    def test_addon_requires(self):
        data = self.manifest()
        del data["addons"]["persistence"]
        self.assertIn("[addons.publisher]: requires add-on 'persistence'", self.errors(data))

    def test_addon_conflicts(self):
        data = self.manifest()
        data["addons"].update({"cqrs": {}, "active-record": {}})
        self.assertIn("[addons.cqrs]: conflicts with add-on 'active-record'", self.errors(data))

    def test_addon_not_supported_on_base(self):
        data = self.manifest()
        data["architecture"] = {"base": "layered"}
        data["addons"]["cqrs"] = {}
        self.assertIn("[addons.cqrs]: not supported on base 'layered'", self.errors(data))

    def test_addon_options(self):
        data = self.manifest()
        data["addons"]["publisher"] = {"outbox": "yes", "color": "blue"}
        data["addons"]["persistence"] = {"database": "oracle"}
        errors = self.errors(data)
        self.assertIn("[addons.publisher].outbox: 'yes' is not a boolean", errors)
        self.assertIn("[addons.publisher].color: unknown option", errors)
        self.assertIn("[addons.publisher].broker: missing required option", errors)
        self.assertIn("[addons.persistence].database: 'oracle' is not valid", errors)


class QueriesTest(ManifestTestCase):
    def test_addons_are_ordered_by_dependency(self):
        data = self.manifest()
        data["addons"] = {"publisher": {"broker": "kafka"}, "rest-api": {}, "persistence": {}}
        self.assertEqual(hm.ordered_addons(data, self.catalog), ["rest-api", "persistence", "publisher"])

    def test_application_order_adds_required_addons(self):
        ordered, added = hm.application_order(["publisher", "rest-api"], self.catalog)
        self.assertEqual(ordered, ["rest-api", "persistence", "publisher"])
        self.assertEqual(added, ["persistence"])
        with self.assertRaises(hm.ManifestError):
            hm.application_order(["teleport"], self.catalog)

    def test_lookup(self):
        self.assertEqual(hm.lookup(self.manifest(), "architecture.base"), "hexagonal")
        with self.assertRaises(KeyError):
            hm.lookup(self.manifest(), "architecture.missing")


class AddAddonTest(ManifestTestCase):
    def test_appends_table_and_keeps_existing_text(self):
        before = self.manifest_path.read_text(encoding="utf-8")
        errors = hm.add_addon(self.manifest_path, "rest-api", {}, self.catalog)
        after = self.manifest_path.read_text(encoding="utf-8")
        self.assertEqual(errors, [])
        self.assertTrue(after.startswith(before))
        self.assertIn("# Orders service", after)
        self.assertIn("rest-api", self.manifest()["addons"])

    def test_writes_typed_options(self):
        del_publisher = self.manifest_path.read_text(encoding="utf-8").split("[addons.publisher]")[0]
        self.manifest_path.write_text(del_publisher, encoding="utf-8")
        options = hm.parse_assignments(
            ["broker=rabbitmq", "outbox=false"], self.catalog.addons["publisher"]["options"]
        )
        self.assertEqual(hm.add_addon(self.manifest_path, "publisher", options, self.catalog), [])
        self.assertEqual(self.manifest()["addons"]["publisher"], {"broker": "rabbitmq", "outbox": False})

    def test_refuses_an_addon_already_present(self):
        errors = hm.add_addon(self.manifest_path, "persistence", {}, self.catalog)
        self.assertEqual(errors, ["[addons.persistence]: already in the manifest"])

    def test_does_not_write_an_invalid_result(self):
        before = self.manifest_path.read_text(encoding="utf-8")
        errors = hm.add_addon(self.manifest_path, "later", {}, self.catalog)
        self.assertTrue(errors)
        self.assertEqual(self.manifest_path.read_text(encoding="utf-8"), before)

    def test_rejects_malformed_assignment(self):
        with self.assertRaises(hm.ManifestError):
            hm.parse_assignments(["broker"], {})

    def test_leaves_the_release_alone(self):
        hm.add_addon(self.manifest_path, "rest-api", {}, self.catalog)
        self.assertNotIn("horreo-version", self.manifest())


class StampTest(ManifestTestCase):
    def test_adds_the_key_after_schema(self):
        text = hm.stamp_text("schema = 1\n\n[project]\n", "1.2.3")
        self.assertEqual(text, 'schema = 1\nhorreo-version = "1.2.3"\n\n[project]\n')

    def test_keeps_a_recorded_release_in_any_spelling(self):
        for line in ('horreo-version = "0.0.9"', "horreo-version = '0.0.9'  # by hand", 'horreo-version="9.0.0"'):
            with self.subTest(line=line):
                text = f"schema = 1\r\n{line}\r\n"
                self.assertEqual(hm.stamp_text(text, "1.0.0"), text)

    def test_command_line_stamps_the_file_and_keeps_the_rest(self):
        before = self.manifest_path.read_text(encoding="utf-8")
        code, out, _ = self.run_cli("stamp", "--manifest", str(self.manifest_path))
        self.assertEqual(code, 0)
        self.assertIn(hm.HORREO_VERSION, out)
        after = self.manifest_path.read_text(encoding="utf-8")
        self.assertEqual(after.replace(f'horreo-version = "{hm.HORREO_VERSION}"\n', "", 1), before)
        self.assertEqual(hm.validate_manifest(self.manifest(), self.catalog), [])

    def test_validate_checks_the_format(self):
        data = self.manifest()
        data["horreo-version"] = "0.1"
        self.assertIn("horreo-version: '0.1' is not a release", self.errors(data))
        data["horreo-version"] = "0.1.0"
        self.assertEqual(self.errors(data), "")


class CheckCatalogTest(ManifestTestCase):
    def test_fixture_catalog_is_consistent(self):
        self.assertEqual(hm.check_catalog(self.catalog), [])

    def test_repository_catalog_is_consistent(self):
        self.assertEqual(hm.check_catalog(hm.load_catalog(REPO_ROOT / "catalog")), [])

    def test_detects_broken_references(self):
        self.catalog.addons["publisher"]["requires"] = ["ghost"]
        self.catalog.addons["cqrs"]["supported_bases"] = ["nowhere"]
        errors = "\n".join(hm.check_catalog(self.catalog))
        self.assertIn("addons.publisher: unknown add-on 'ghost' in 'requires'", errors)
        self.assertIn("addons.cqrs: unknown base 'nowhere'", errors)

    def test_detects_requires_cycle(self):
        self.catalog.addons["persistence"]["requires"] = ["publisher"]
        self.assertIn("'requires' forms a cycle", "\n".join(hm.check_catalog(self.catalog)))

    def test_required_addon_must_support_the_same_bases(self):
        self.catalog.addons["persistence"]["supported_bases"] = ["hexagonal"]
        errors = "\n".join(hm.check_catalog(self.catalog))
        self.assertIn("requires 'persistence', which does not support base", errors)

    def test_detects_invalid_option_definitions(self):
        options = self.catalog.addons["publisher"]["options"]
        options["broker"]["default"] = "sqs"
        options["outbox"]["default"] = "yes"
        options["bad"] = {}
        errors = "\n".join(hm.check_catalog(self.catalog))
        self.assertIn("default 'sqs' is not one of", errors)
        self.assertIn("default 'yes' is not a boolean", errors)
        self.assertIn("options.bad: needs exactly one of 'values' or 'type'", errors)

    def test_presets_are_checked(self):
        self.catalog.presets = {
            "ok": {"base": "hexagonal", "addons": ["persistence", "publisher"]},
            "broken": {"base": "layered", "addons": ["publisher", "cqrs"]},
        }
        errors = hm.check_catalog(self.catalog)
        self.assertEqual(len([error for error in errors if error.startswith("presets.ok")]), 0)
        joined = "\n".join(errors)
        self.assertIn("presets.broken: add-on 'publisher' requires 'persistence'", joined)
        self.assertIn("presets.broken: add-on 'cqrs' does not support base 'layered'", joined)


class CommandLineTest(ManifestTestCase):
    def common(self) -> list[str]:
        return ["--manifest", str(self.manifest_path), "--catalog", str(self.catalog_dir)]

    def test_validate_ok(self):
        code, out, _ = self.run_cli("validate", *self.common())
        self.assertEqual(code, 0)
        self.assertIn("OK", out)

    def test_validate_reports_problems(self):
        self.manifest_path.write_text(
            self.manifest_path.read_text(encoding="utf-8").replace('"kafka"', '"sqs"'), encoding="utf-8"
        )
        code, _, err = self.run_cli("validate", *self.common())
        self.assertEqual(code, 1)
        self.assertIn("'sqs' is not valid", err)

    def test_a_reserved_word_stops_validate_and_not_the_queries(self):
        self.manifest_path.write_text(
            self.manifest_path.read_text(encoding="utf-8").replace("com.acme.orders", "com.acme.case"), encoding="utf-8"
        )
        code, _, err = self.run_cli("validate", *self.common())
        self.assertEqual(code, 1)
        self.assertIn("'case' is a reserved word", err)
        code, out, _ = self.run_cli("get", "project.base-package", "--manifest", str(self.manifest_path))
        self.assertEqual((code, out.strip()), (0, "com.acme.case"))
        code, _, _ = self.run_cli("has-addon", "persistence", "--manifest", str(self.manifest_path))
        self.assertEqual(code, 0)

    def test_missing_manifest_is_an_input_error(self):
        code, _, err = self.run_cli("validate", "--manifest", str(self.tmp / "nope.toml"), "--catalog", str(self.catalog_dir))
        self.assertEqual(code, 2)
        self.assertIn("file not found", err)

    def test_invalid_toml_is_an_input_error(self):
        self.manifest_path.write_text("schema = ", encoding="utf-8")
        code, _, err = self.run_cli("validate", *self.common())
        self.assertEqual(code, 2)
        self.assertIn("invalid TOML", err)

    def test_get(self):
        code, out, _ = self.run_cli("get", "project.base-package", "--manifest", str(self.manifest_path))
        self.assertEqual((code, out.strip()), (0, "com.acme.orders"))
        code, _, _ = self.run_cli("get", "project.nope", "--manifest", str(self.manifest_path))
        self.assertEqual(code, 1)

    def test_has_addon(self):
        self.assertEqual(self.run_cli("has-addon", "persistence", "--manifest", str(self.manifest_path))[0], 0)
        self.assertEqual(self.run_cli("has-addon", "cqrs", "--manifest", str(self.manifest_path))[0], 1)

    def test_addons_lists_in_dependency_order(self):
        code, out, _ = self.run_cli("addons", *self.common())
        self.assertEqual((code, out.split()), (0, ["persistence", "publisher"]))

    def test_add_addon(self):
        code, out, _ = self.run_cli("add-addon", "cqrs", *self.common())
        self.assertEqual(code, 0)
        self.assertIn("added [addons.cqrs]", out)
        code, _, err = self.run_cli("add-addon", "cqrs", *self.common())
        self.assertEqual(code, 1)
        self.assertIn("already in the manifest", err)

    def test_order(self):
        code, out, err = self.run_cli("order", "publisher", "--catalog", str(self.catalog_dir))
        self.assertEqual((code, out.split()), (0, ["persistence", "publisher"]))
        self.assertIn("added because required: persistence", err)
        self.assertEqual(self.run_cli("order", "teleport", "--catalog", str(self.catalog_dir))[0], 2)

    def test_check_catalog(self):
        code, out, _ = self.run_cli("check-catalog", "--catalog", str(self.catalog_dir))
        self.assertEqual(code, 0)
        self.assertIn("catalog: OK", out)


if __name__ == "__main__":
    unittest.main()


class FindManifestTest(ManifestTestCase):
    """Without --manifest, the nearest horreo.toml here or above is used."""

    def setUp(self):
        super().setUp()
        self.manifest_path.unlink()
        self.repo = self.tmp / "repo"
        (self.repo / ".git").mkdir(parents=True)
        self.orders = write(self.repo / "services/orders-service/horreo.toml", MANIFEST)
        self.stock = write(self.repo / "services/stock-service/horreo.toml", MANIFEST.replace("orders", "stock"))
        (self.repo / "services/orders-service/src/main/java").mkdir(parents=True)

    def run_in(self, directory: Path, *argv: str) -> tuple[int, str, str]:
        with contextlib.chdir(directory):
            return self.run_cli(*argv)

    def test_from_the_project_folder(self):
        code, out, err = self.run_in(self.repo / "services/orders-service", "get", "project.name")
        self.assertEqual((code, out.strip(), err), (0, "orders-service", ""))

    def test_from_a_folder_inside_the_project(self):
        code, out, err = self.run_in(self.repo / "services/orders-service/src/main/java", "get", "project.name")
        self.assertEqual((code, out.strip()), (0, "orders-service"))
        self.assertIn("using ../../../horreo.toml", err)

    def test_from_the_repository_root_lists_the_projects(self):
        code, out, err = self.run_in(self.repo, "validate", "--catalog", str(self.catalog_dir))
        self.assertEqual((code, out), (2, ""))
        self.assertIn("no horreo.toml in . or above; 2 below it", err)
        self.assertIn("services/orders-service/horreo.toml", err)
        self.assertIn("services/stock-service/horreo.toml", err)
        self.assertIn("--manifest", err)

    def test_one_project_below_is_listed_not_chosen(self):
        self.stock.unlink()
        code, _, err = self.run_in(self.repo, "has-addon", "persistence")
        self.assertEqual(code, 2)
        self.assertIn("1 below it", err)

    def test_build_output_and_hidden_folders_are_not_searched(self):
        self.orders.unlink()
        self.stock.unlink()
        write(self.repo / "services/orders-service/target/classes/horreo.toml", MANIFEST)
        write(self.repo / ".claude/copy/horreo.toml", MANIFEST)
        code, _, err = self.run_in(self.repo, "get", "project.name")
        self.assertEqual(code, 2)
        self.assertIn("file not found in . or above", err)

    def test_the_search_stops_at_the_repository_root(self):
        write(self.tmp / "horreo.toml", MANIFEST)
        code, _, err = self.run_in(self.repo / "services", "get", "project.name")
        self.assertEqual(code, 2)
        self.assertIn("2 below it", err)

    def test_without_git_only_the_current_folder_is_searched(self):
        write(self.tmp / "plain/horreo.toml", MANIFEST)
        (self.tmp / "plain/src").mkdir()
        code, out, err = self.run_in(self.tmp / "plain/src", "get", "project.name")
        self.assertEqual((code, out), (2, ""))
        self.assertIn("file not found in . or above", err)

    def test_without_git_the_manifest_in_the_current_folder_is_found(self):
        write(self.tmp / "plain/horreo.toml", MANIFEST)
        code, out, _ = self.run_in(self.tmp / "plain", "get", "project.name")
        self.assertEqual((code, out.strip()), (0, "orders-service"))

    def test_add_addon_writes_the_manifest_found(self):
        code, _, _ = self.run_in(
            self.repo / "services/orders-service/src", "add-addon", "cqrs", "--catalog", str(self.catalog_dir)
        )
        self.assertEqual(code, 0)
        self.assertIn("[addons.cqrs]", self.orders.read_text(encoding="utf-8"))

    def test_an_explicit_manifest_wins(self):
        code, out, _ = self.run_in(self.repo, "get", "project.name", "--manifest", str(self.stock))
        self.assertEqual((code, out.strip()), (0, "stock-service"))
