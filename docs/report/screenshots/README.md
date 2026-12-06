# Screenshots for the report

Save your screenshots here with these names (PNG or JPG), then run
`python docs/report/make_report.py` again. Missing ones appear as a placeholder box.

| File name | What to capture |
|---|---|
| `plan-board.png` | GitHub Projects board with To Do / In Progress / Done columns |
| `github-branches.png` | GitHub repository showing main, develop and the feature branches |
| `jenkins-build-success.png` | Jenkins Stage View of a successful run started by a push |
| `jenkins-test-failed.png` | Failed run: Test stage red, Docker/Deploy stages skipped |
| `jenkins-test-passed.png` | Successful run after the fix, with the JUnit test report |
| `github-releases.png` | Tags v1.0.0 and v1.1.0 on GitHub (and/or CHANGELOG.md) |

Optional terminal captures (added to the report automatically when present):

```bash
git log --oneline --graph --all --decorate > docs/report/captures/git-log.txt
git tag -n > docs/report/captures/git-tags.txt
```
