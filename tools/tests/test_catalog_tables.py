import unittest

from support import TempDirTestCase, quiet, write

import catalog_tables

BASES = """
    schema = 1

    [bases.layered]
    description = "Layers."
    status = "stable"

    [bases.hexagonal]
    description = "Ports."
    status = "stable"
    namings = ["ports-and-adapters", "clean"]
"""

ADDONS = """
    schema = 1

    [addons.persistence]
    description = "Tables."
    status = "stable"
    requires = []
    supported_bases = ["layered", "hexagonal"]

    [addons.saga]
    description = "Sagas."
    status = "experimental"
    requires = ["persistence"]
    supported_bases = ["hexagonal"]
"""


class CatalogTablesTest(TempDirTestCase):
    def setUp(self):
        super().setUp()
        write(self.tmp / "catalog/bases.toml", BASES)
        write(self.tmp / "catalog/addons.toml", ADDONS)

    def readme(self, body: str) -> None:
        write(self.tmp / "README.md", body)

    def test_fills_the_addons_table_from_the_catalog(self):
        self.readme("Intro\n<!-- catalog:addons:start -->\nold\n<!-- catalog:addons:end -->\nOutro\n")
        self.assertEqual(catalog_tables.update(self.tmp, check=False), ["README.md"])
        text = (self.tmp / "README.md").read_text(encoding="utf-8")
        self.assertIn("| [`persistence`](docs/architecture/addons/persistence.md) | Tables. | — | all | stable |", text)
        self.assertIn("| [`saga`](docs/architecture/addons/saga.md) | Sagas. | `persistence` | `hexagonal` only | **experimental** |", text)
        self.assertTrue(text.startswith("Intro\n") and text.endswith("<!-- catalog:addons:end -->\nOutro\n"))
        self.assertNotIn("old", text)

    def test_bases_table_names_the_variants(self):
        self.readme("<!-- catalog:bases:start -->\n<!-- catalog:bases:end -->\n")
        catalog_tables.update(self.tmp, check=False)
        text = (self.tmp / "README.md").read_text(encoding="utf-8")
        self.assertIn("| Namings: `ports-and-adapters`, `clean` | stable |", text)
        self.assertIn("| [`layered`](docs/architecture/bases/layered.md) | Layers. | — | stable |", text)

    def test_links_are_relative_to_the_document(self):
        write(self.tmp / "docs/architecture/README.md", "<!-- catalog:addons:start -->\n<!-- catalog:addons:end -->\n")
        catalog_tables.update(self.tmp, check=False)
        text = (self.tmp / "docs/architecture/README.md").read_text(encoding="utf-8")
        self.assertIn("[`saga`](addons/saga.md)", text)

    def test_check_reports_stale_tables_and_writes_nothing(self):
        self.readme("<!-- catalog:addons:start -->\nold\n<!-- catalog:addons:end -->\n")
        self.assertEqual(quiet(catalog_tables.main, ["--check", "--root", str(self.tmp)]), 1)
        self.assertIn("old", (self.tmp / "README.md").read_text(encoding="utf-8"))
        catalog_tables.update(self.tmp, check=False)
        self.assertEqual(quiet(catalog_tables.main, ["--check", "--root", str(self.tmp)]), 0)

    def test_unknown_table_is_an_error(self):
        self.readme("<!-- catalog:presets:start -->\n<!-- catalog:presets:end -->\n")
        self.assertEqual(quiet(catalog_tables.main, ["--root", str(self.tmp)]), 2)


if __name__ == "__main__":
    unittest.main()
