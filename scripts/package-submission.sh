#!/usr/bin/env bash
# Builds target/submission.zip from the last commit, plus the output files in output/ if that folder
# exists. Run it from the project folder, in Git Bash or on Linux. Needs git and the jar tool of any
# JDK.
#
# The README in the zip must list our usernames, names and ids. They come from team.txt, which git
# ignores because the repository may be public. team.txt is a Markdown table: the header
# | Username | Name | ID |, then the line |---|---|---|, then one row per student.
set -euo pipefail

readonly TEAM_FILE=team.txt
readonly TEAM_MARKER='<!-- team -->'
readonly FOLDER=target/submission
readonly ARCHIVE=target/submission.zip

if [[ ! -f $TEAM_FILE ]]; then
  echo "Missing $TEAM_FILE: create it with a table of usernames, names and ids." >&2
  exit 1
fi
if ! grep -qF '| Username | Name | ID |' "$TEAM_FILE" || ! grep -qxF '|---|---|---|' "$TEAM_FILE" \
  || (( $(grep -c '^|' "$TEAM_FILE") < 3 )); then
  echo "$TEAM_FILE needs the header, the line |---|---|---| and at least one student." >&2
  exit 1
fi
if [[ -n $(git status --porcelain) ]]; then
  echo "Commit your changes first: the zip is built from the last commit." >&2
  exit 1
fi

rm -rf "$FOLDER" "$ARCHIVE"
mkdir -p "$FOLDER"
git archive HEAD | tar -x -C "$FOLDER"

grep -qF "$TEAM_MARKER" "$FOLDER/README.md"
sed -i -e "/$TEAM_MARKER/{r $TEAM_FILE" -e 'd}' "$FOLDER/README.md"

if [[ -d output ]]; then
  cp -r output "$FOLDER/"
fi

jar --create --no-manifest --file "$ARCHIVE" -C "$FOLDER" .
echo "Created $ARCHIVE ($(du -h "$ARCHIVE" | cut -f1))"
