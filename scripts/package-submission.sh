#!/usr/bin/env bash
# Builds target/submission.zip from the last commit, with the output of the full run as
# output.tar.xz. The output is compressed with xz because as plain text it does not fit the
# submission site's size limit. Run it from the project folder, in Git Bash or on Linux. Needs git,
# tar, xz and the jar tool of any JDK.
#
# The README in the zip must list our usernames, names and ids. They come from team.txt, which git
# ignores because the repository may be public. team.txt is a Markdown table: the header
# | Username | Name | ID |, then the line |---|---|---|, then one row per student.
set -euo pipefail

readonly TEAM_FILE=team.txt
readonly TEAM_MARKER='<!-- team -->'
readonly OUTPUT_FOLDER=output
# The full run writes one file per reducer of the sort job.
readonly OUTPUT_FILE_COUNT=16
readonly FOLDER=target/submission
readonly ARCHIVE=target/submission.zip
# The submission site accepts files of up to 50 MB. Read as 50,000,000 bytes, the stricter of the two
# readings, so that a zip that passes fits either one.
readonly SIZE_LIMIT_BYTES=50000000

if [[ ! -f $TEAM_FILE ]]; then
  echo "Missing $TEAM_FILE: create it with a table of usernames, names and ids." >&2
  exit 1
fi
if ! grep -qF '| Username | Name | ID |' "$TEAM_FILE" || ! grep -qxF '|---|---|---|' "$TEAM_FILE" \
  || (( $(grep -c '^|' "$TEAM_FILE") < 3 )); then
  echo "$TEAM_FILE needs the header, the line |---|---|---| and at least one student." >&2
  exit 1
fi
shopt -s nullglob
output_files=("$OUTPUT_FOLDER"/part-r-[0-9][0-9][0-9][0-9][0-9])
shopt -u nullglob
if (( ${#output_files[@]} != OUTPUT_FILE_COUNT )); then
  echo "Expected the $OUTPUT_FILE_COUNT part-r-* files of the full run in $OUTPUT_FOLDER/, found ${#output_files[@]}." >&2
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

# Only the result files, so that nothing else that lands in output/ reaches the graders.
# Owner 0 keeps the local account name out of the archive.
tar --owner=0 --group=0 --numeric-owner -cf - "${output_files[@]}" | xz -9 -T0 > "$FOLDER/output.tar.xz"

jar --create --no-manifest --file "$ARCHIVE" -C "$FOLDER" .
archive_bytes=$(wc -c < "$ARCHIVE")
if (( archive_bytes > SIZE_LIMIT_BYTES )); then
  echo "$ARCHIVE has $archive_bytes bytes, over the limit of $SIZE_LIMIT_BYTES." >&2
  rm -f "$ARCHIVE"
  exit 1
fi
echo "Created $ARCHIVE ($archive_bytes bytes)"
