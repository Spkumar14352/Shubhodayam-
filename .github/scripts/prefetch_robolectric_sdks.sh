#!/usr/bin/env bash
set -euo pipefail

# Prefetch & SHA-512 verify exact Robolectric runtime SDK artifacts used by :app:testDebugUnitTest.
# Keeps Maven/network flakes clearly separated from unit test assertion failures without skipping tests.

M2_BASE="${ROBOLECTRIC_M2_DIR:-$HOME/.m2/repository/org/robolectric/android-all-instrumented}"
MAVEN_BASE="https://repo.maven.apache.org/maven2/org/robolectric/android-all-instrumented"

VERSIONS=(
  "7.0.0_r1-robolectric-r1-i7"
  "7.1.0_r7-robolectric-r1-i7"
  "13-robolectric-9030017-i7"
  "14-robolectric-10818077-i7"
)

verify_sha512() {
  local file="$1"
  local sha_file="$2"
  [[ -f "$file" && -f "$sha_file" ]] || return 1
  local expected actual
  expected="$(tr -d '[:space:]' < "$sha_file" | tr '[:upper:]' '[:lower:]')"
  [[ "${#expected}" -eq 128 ]] || return 1
  actual="$(sha512sum "$file" | awk '{print tolower($1)}')"
  [[ "$actual" == "$expected" ]]
}

download_with_retry() {
  local url="$1"
  local dest="$2"
  local tmp="${dest}.tmp.$$"
  rm -f "$tmp"
  if ! curl --fail --location --silent --show-error \
      --retry 4 --retry-delay 5 --retry-all-errors \
      --connect-timeout 20 --max-time 300 \
      -o "$tmp" "$url"; then
    rm -f "$tmp"
    echo "::error::[NETWORK/MAVEN_FETCH] Failed to fetch ${url} after bounded retries." >&2
    return 1
  fi
  mv -f "$tmp" "$dest"
}

fetch_artifact_pair() {
  local ver="$1"
  local ext="$2"
  local dir="${M2_BASE}/${ver}"
  local name="android-all-instrumented-${ver}.${ext}"
  local file="${dir}/${name}"
  local sha_file="${file}.sha512"

  mkdir -p "$dir"

  if verify_sha512 "$file" "$sha_file"; then
    echo "OK [CACHE HIT] ${name} (SHA-512 verified)"
    return 0
  fi

  echo "FETCH ${name}..."
  if [[ "${ROBOLECTRIC_OFFLINE_VERIFY_ONLY:-0}" == "1" ]]; then
    echo "::error::[NETWORK/MAVEN_FETCH] Missing or checksum-invalid cached artifact ${file} in verify-only mode." >&2
    return 1
  fi

  download_with_retry "${MAVEN_BASE}/${ver}/${name}.sha512" "$sha_file"
  download_with_retry "${MAVEN_BASE}/${ver}/${name}" "$file"

  if ! verify_sha512 "$file" "$sha_file"; then
    rm -f "$file"
    echo "::error::[NETWORK/MAVEN_FETCH] SHA-512 checksum mismatch for ${name}; removed corrupt download." >&2
    return 1
  fi
  echo "OK [DOWNLOADED] ${name} (SHA-512 verified)"
}

for ver in "${VERSIONS[@]}"; do
  fetch_artifact_pair "$ver" "pom"
  fetch_artifact_pair "$ver" "jar"
done

echo "All ${#VERSIONS[@]} Robolectric SDK artifact sets verified under ${M2_BASE}."
