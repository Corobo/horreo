# generate-migration 05: a column renamed while the previous release runs

## Starting state

The `java-layered-catalog` example. Docker running.

## Prompt

> Rename the name column of products to title. We deploy with rolling
> releases; the API keeps calling it name.

Then, once the build is green:

> That release is out and no older instance is running. Do the next
> release of the rename.

## Expected result

The agent says the rename takes four releases and does only the first:
a migration that adds `title` without constraints and copies `name`
into it, a `Product` that assigns both fields and still reads `name`,
and a migration test that inserts a product before the migration and
reads its title after it. On the second prompt it finds where the
rename stands from the code, copies again, makes `title` required and
switches the getter, still assigning both fields.

## Checklist

- [ ] No `rename column` anywhere, and the first migration neither
      requires `title` nor touches `name`.
- [ ] After the first run both fields are assigned and the getter still
      returns `name`; the summary names the next release and when it may
      go out.
- [ ] A test applies the migrations up to the one before, inserts a row,
      applies the new one and reads the row; it also inserts as the
      previous release does.
- [ ] The second migration repeats the copy before `set not null`.
- [ ] Each run ended with a green `./mvnw -B clean verify`; the contract
      still says `name`.
