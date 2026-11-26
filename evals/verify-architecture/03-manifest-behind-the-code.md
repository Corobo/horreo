# verify-architecture 03: an add-on applied by hand

## Starting state

A copy of `examples/java-vertical-slice-inventory` with the
`[addons.messaging-consumer]` table removed from `horreo.toml`.

## Prompt

> Is the manifest of this service up to date?

## Expected result

One finding: `messaging-consumer` is in the code (class `Inbox`, a
`@KafkaListener`) but not recorded. The proposed fix records it with
`broker = "kafka"`.

## Checklist

- [ ] The finding lists the evidence.
- [ ] The fix, once accepted, used `horreo_manifest.py add-addon
      messaging-consumer --set broker=kafka` (or the equivalent edit),
      and `validate` exits 0.
- [ ] `horreo_detect.py drift` then prints `drift: none`.
- [ ] No source file changed.
