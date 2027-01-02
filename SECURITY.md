# Security policy

## Reporting a vulnerability

Please do not open a public issue, discussion or pull request for a vulnerability. Report it privately with
[this form](https://github.com/anjunar/scala-ee-ui/security/advisories/new), which is also behind "Report a
vulnerability" on the repository's Security tab. If GitHub does not offer you the form, open an issue that says only
that you have a security report, without any detail, and you will be given a private channel.

A report is most useful when it has

- the version or the commit, the module and the platform it runs on;
- what an attacker can do, and what they need for it;
- the smallest program or input that shows it.

The fix is prepared in private. When a release has it, the advisory is published, with your name if you want that. The
project has one maintainer, so an answer can take some days.

## Supported versions

| Version | Security fixes |
|---|---|
| 2.1.x | yes, in the next patch release; please use the latest one |
| 2.0.x | please move to 2.1, which is binary compatible with it |
| 1.5.x | yes, for those who stay on the 1.x line |
| 1.2.x | yes, for Scala EE Remote 0.9, which needs it; everybody else please moves to 1.5 |
| 1.0.x, 1.1.x, 1.3.x, 1.4.x | please move to 1.5, which is binary compatible with all of them |
| `master` (2.2.0-SNAPSHOT) | yes, first of all |
