import contextlib
import io
import os
import unittest

from support import TempDirTestCase, write

import render

MANIFEST = """
    schema = 1

    [project]
    name = "orders-service"
    group = "com.acme"
    base-package = "com.acme.orders"

    [stack]
    language = "java"
    java = 25
"""


class RenderTest(TempDirTestCase):
    def setUp(self):
        super().setUp()
        self.templates = self.tmp / "templates"
        self.dest = self.tmp / "project"
        self.variables = render.with_path_twins({"basePackage": "com.acme.orders", "projectName": "orders-service"})

    def test_manifest_variables(self):
        import tomllib

        manifest = tomllib.loads(write(self.tmp / "horreo.toml", MANIFEST).read_text(encoding="utf-8"))
        self.assertEqual(
            render.manifest_variables(manifest),
            {
                "projectName": "orders-service",
                "group": "com.acme",
                "basePackage": "com.acme.orders",
                "javaVersion": "25",
            },
        )

    def test_path_twins_only_for_dotted_values(self):
        self.assertEqual(self.variables["basePackagePath"], "com/acme/orders")
        self.assertNotIn("projectNamePath", self.variables)

    def test_renders_contents_and_paths(self):
        write(
            self.templates / "src/main/java/{{basePackagePath}}/Application.java",
            "package {{basePackage}};\n// {{projectName}}\n",
        )
        created, skipped = render.render(self.templates, self.dest, self.variables)
        target = self.dest / "src/main/java/com/acme/orders/Application.java"
        self.assertEqual((created, skipped), ([target], []))
        self.assertEqual(target.read_text(encoding="utf-8"), "package com.acme.orders;\n// orders-service\n")

    def test_renders_a_single_file(self):
        template = write(self.templates / "pom.xml", "<name>{{projectName}}</name>\n")
        render.render(template, self.dest / "pom.xml", self.variables)
        self.assertEqual((self.dest / "pom.xml").read_text(encoding="utf-8"), "<name>orders-service</name>\n")

    def test_existing_files_are_skipped_unless_forced(self):
        write(self.templates / "README.md", "# {{projectName}}\n")
        existing = write(self.dest / "README.md", "mine\n")

        created, skipped = render.render(self.templates, self.dest, self.variables)
        self.assertEqual((created, skipped), ([], [existing]))
        self.assertEqual(existing.read_text(encoding="utf-8"), "mine\n")

        render.render(self.templates, self.dest, self.variables, force=True)
        self.assertEqual(existing.read_text(encoding="utf-8"), "# orders-service\n")

    def test_unknown_placeholder_writes_nothing(self):
        write(self.templates / "a.txt", "{{projectName}}\n")
        write(self.templates / "b.txt", "{{mystery}}\n")
        with self.assertRaises(render.UnknownPlaceholders) as raised:
            render.render(self.templates, self.dest, self.variables)
        self.assertIn("mystery", str(raised.exception))
        self.assertFalse(self.dest.exists())

    def test_github_expressions_and_spaced_braces_are_left_alone(self):
        text = "run: ${{secrets.TOKEN}} ${{ matrix.java }} {{ notAPlaceholder }}\n"
        write(self.templates / "ci.yml", text)
        render.render(self.templates, self.dest, self.variables)
        self.assertEqual((self.dest / "ci.yml").read_text(encoding="utf-8"), text)

    def test_binary_files_are_copied(self):
        payload = b"\xff\xfe\x00{{projectName}}"
        (self.templates).mkdir(parents=True)
        (self.templates / "wrapper.jar").write_bytes(payload)
        render.render(self.templates, self.dest, self.variables)
        self.assertEqual((self.dest / "wrapper.jar").read_bytes(), payload)

    def test_file_mode_is_kept(self):
        script = write(self.templates / "mvnw", "#!/bin/sh\n")
        os.chmod(script, 0o755)
        render.render(self.templates, self.dest, self.variables)
        self.assertTrue(os.access(self.dest / "mvnw", os.X_OK))

    def test_vars_file_resolves_earlier_variables(self):
        vars_file = write(
            self.tmp / "namings.toml",
            """
            [clean]
            applicationPackage = "{{basePackage}}.usecase"
            portInPackage = "{{applicationPackage}}.port.in"
            """,
        )
        loaded = render.file_variables(f"{vars_file}:clean", {"basePackage": "com.acme.orders"})
        self.assertEqual(
            loaded,
            {
                "applicationPackage": "com.acme.orders.usecase",
                "portInPackage": "com.acme.orders.usecase.port.in",
            },
        )

    def test_vars_file_errors(self):
        vars_file = write(self.tmp / "vars.toml", '[a]\nx = "{{nope}}"\n[b]\ny = 1\n')
        for spec in (f"{vars_file}:a", f"{vars_file}:b", f"{vars_file}:missing", str(self.tmp / "none.toml")):
            with self.subTest(spec=spec):
                with self.assertRaises(render.RenderError):
                    render.file_variables(spec, {})

    def test_dry_run_reports_without_writing(self):
        write(self.templates / "a.txt", "x\n")
        created, _ = render.render(self.templates, self.dest, self.variables, dry_run=True)
        self.assertEqual(created, [self.dest / "a.txt"])
        self.assertFalse(self.dest.exists())

    def test_missing_template(self):
        with self.assertRaises(render.RenderError):
            render.render(self.tmp / "nope", self.dest, self.variables)


class CommandLineTest(TempDirTestCase):
    def run_cli(self, *argv: str) -> tuple[int, str, str]:
        out, err = io.StringIO(), io.StringIO()
        with contextlib.redirect_stdout(out), contextlib.redirect_stderr(err):
            code = render.main([str(arg) for arg in argv])
        return code, out.getvalue(), err.getvalue()

    def test_manifest_and_vars_are_combined(self):
        manifest = write(self.tmp / "horreo.toml", MANIFEST)
        write(self.tmp / "t/{{basePackagePath}}/{{aggregate}}.java", "package {{basePackage}}; // Java {{javaVersion}}\n")
        code, out, _ = self.run_cli(self.tmp / "t", self.tmp / "out", "--manifest", manifest, "--var", "aggregate=Order")
        self.assertEqual(code, 0)
        self.assertIn("created", out)
        rendered = self.tmp / "out/com/acme/orders/Order.java"
        self.assertEqual(rendered.read_text(encoding="utf-8"), "package com.acme.orders; // Java 25\n")

    def test_vars_file_option(self):
        vars_file = write(self.tmp / "vars.toml", '[x]\ndomainPackage = "{{basePackage}}.domain"\n')
        write(self.tmp / "t/{{domainPackagePath}}/package-info.java", "package {{domainPackage}};\n")
        code, _, _ = self.run_cli(
            self.tmp / "t", self.tmp / "out", "--var", "basePackage=com.acme", "--vars-file", f"{vars_file}:x"
        )
        self.assertEqual(code, 0)
        self.assertTrue((self.tmp / "out/com/acme/domain/package-info.java").is_file())

    def test_exit_codes(self):
        write(self.tmp / "t/a.txt", "{{mystery}}\n")
        self.assertEqual(self.run_cli(self.tmp / "t", self.tmp / "out")[0], 1)
        self.assertEqual(self.run_cli(self.tmp / "nope", self.tmp / "out")[0], 2)
        self.assertEqual(self.run_cli(self.tmp / "t", self.tmp / "out", "--var", "broken")[0], 2)


if __name__ == "__main__":
    unittest.main()
