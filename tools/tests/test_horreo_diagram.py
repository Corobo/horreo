import tomllib
import unittest

from support import REPO_ROOT, TempDirTestCase, quiet, write

import horreo_diagram as diagram_tool
import horreo_manifest as hm

CATALOG = hm.load_catalog(REPO_ROOT / "catalog")
EXAMPLES = REPO_ROOT / "examples"


def draw(name: str) -> list[str]:
    root = EXAMPLES / name
    manifest = tomllib.loads((root / "horreo.toml").read_text(encoding="utf-8"))
    return diagram_tool.diagram(root, manifest, CATALOG)


class ExampleDiagramsTest(unittest.TestCase):
    def test_hexagonal_shows_the_adapters_that_exist(self):
        lines = draw("java-hexagonal-orders")
        self.assertEqual(lines[0], "flowchart LR")
        for node in ('in_rest["rest"]', 'in_scheduling["scheduling"]', 'out_persistence["persistence"]'):
            self.assertTrue(any(node in line for line in lines), node)
        self.assertIn("    outbound -- implements --> ports_out", lines)

    def test_layered_is_a_chain_of_layers(self):
        lines = draw("java-layered-catalog")
        self.assertEqual(lines[0], "flowchart TB")
        self.assertIn("    controller --> service", lines)
        self.assertIn("    service --> repository", lines)

    def test_vertical_slice_links_features_to_the_shared_concepts_they_import(self):
        lines = draw("java-vertical-slice-inventory")
        self.assertIn("    feature_reservestock --> shared_messaging", lines)
        self.assertIn("    feature_countstock --> shared_stock", lines)
        self.assertNotIn("    feature_countstock --> shared_messaging", lines)

    def test_modular_monolith_draws_dependencies_between_modules(self):
        lines = draw("java-modular-monolith-shop")
        self.assertIn('    module_orders["orders<br/>hexagonal"]', lines)
        self.assertIn("    module_orders --> module_inventory", lines)
        self.assertIn("    module_payments --> module_orders", lines)
        self.assertNotIn("    module_inventory --> module_orders", lines)


class CommandLineTest(TempDirTestCase):
    def test_missing_manifest_exits_1(self):
        self.assertEqual(quiet(diagram_tool.main, ["--root", str(self.tmp), "--catalog", str(REPO_ROOT / "catalog")]), 1)

    def test_code_outside_the_base_is_shown(self):
        for path in ("product/Product.java", "web/ProductController.java"):
            package = "com.acme.catalog." + path.split("/")[0]
            write(self.tmp / "src/main/java/com/acme/catalog" / path, f"package {package};\nclass X {{}}\n")
        manifest = {"project": {"base-package": "com.acme.catalog"}, "architecture": {"base": "layered"}}
        lines = diagram_tool.diagram(self.tmp, manifest, CATALOG)
        self.assertIn('    layers_none["no layers yet"]', lines)
        self.assertIn('    outside["Outside the base: product, web"]', lines)

    def test_layered_clients_hang_from_the_services(self):
        for layer in ("service", "repository", "client"):
            write(self.tmp / f"src/main/java/com/acme/catalog/{layer}/X.java",
                  f"package com.acme.catalog.{layer};\nclass X {{}}\n")
        manifest = {"project": {"base-package": "com.acme.catalog"}, "architecture": {"base": "layered"}}
        lines = diagram_tool.diagram(self.tmp, manifest, CATALOG)
        self.assertIn("    service --> client", lines)
        self.assertNotIn("    client --> repository", lines)
        self.assertFalse(any("outside" in line for line in lines))

    def test_empty_hexagonal_project_says_none_yet(self):
        write(self.tmp / "src/main/java/com/acme/orders/domain/package-info.java", "package com.acme.orders.domain;\n")
        manifest = {"project": {"base-package": "com.acme.orders"}, "architecture": {"base": "hexagonal"}}
        lines = diagram_tool.diagram(self.tmp, manifest, CATALOG)
        self.assertTrue(any('in_none["none yet"]' in line for line in lines))


if __name__ == "__main__":
    unittest.main()
