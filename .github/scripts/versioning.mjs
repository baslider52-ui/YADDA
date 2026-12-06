#!/usr/bin/env node
import { execSync } from "node:child_process";
import { appendFileSync } from "node:fs";
import { pathToFileURL } from "node:url";

export const MAX_MINOR = 3;
export const MAX_PATCH = 12;
export const INITIAL_VERSION = { major: 1, minor: 0, patch: 0 };

const STRICT_REGEX = /^v\.(\d+)\.(\d+)\.(\d+)$/;

export function parseVersion(raw) {
  if (typeof raw !== "string") return null;
  const match = STRICT_REGEX.exec(raw.trim());
  if (!match) return null;
  const major = Number(match[1]);
  const minor = Number(match[2]);
  const patch = Number(match[3]);
  if (
    !Number.isInteger(major) ||
    !Number.isInteger(minor) ||
    !Number.isInteger(patch) ||
    major < 1 ||
    minor < 0 ||
    minor > MAX_MINOR ||
    patch < 0 ||
    patch > MAX_PATCH
  ) {
    return null;
  }
  return { major, minor, patch };
}

export function formatVersion(ver) {
  return `v.${ver.major}.${ver.minor}.${ver.patch}`;
}

export function toVersionCode(ver) {
  return (ver.major - 1) * 52 + ver.minor * 13 + ver.patch + 1;
}

export function compareVersions(a, b) {
  if (a.major !== b.major) return a.major - b.major;
  if (a.minor !== b.minor) return a.minor - b.minor;
  return a.patch - b.patch;
}

export function nextVersion(current) {
  if (current.patch < MAX_PATCH) {
    return { major: current.major, minor: current.minor, patch: current.patch + 1 };
  }
  if (current.minor < MAX_MINOR) {
    return { major: current.major, minor: current.minor + 1, patch: 0 };
  }
  return { major: current.major + 1, minor: 0, patch: 0 };
}

export function nextTag(currentTag) {
  const parsed = parseVersion(currentTag);
  if (!parsed) {
    throw new Error(`Geçersiz sürüm formatı: '${currentTag}'. Beklenen format: v.MAJOR.MINOR.PATCH`);
  }
  return formatVersion(nextVersion(parsed));
}

export function computeNextRelease(existingTags, explicitRefTag = "") {
  const trimmedRef = (explicitRefTag || "").trim();
  if (trimmedRef) {
    const parsedExplicit = parseVersion(trimmedRef);
    if (!parsedExplicit) {
      throw new Error(
        `Geçersiz sürüm etiketi '${trimmedRef}'. Beklenen format: v.MAJOR.MINOR.PATCH (MINOR 0..3, PATCH 0..12).`
      );
    }
    const tag = formatVersion(parsedExplicit);
    return {
      version: parsedExplicit,
      tag,
      versionName: tag,
      versionCode: toVersionCode(parsedExplicit),
      apkFileName: `YADDA-${tag}.apk`,
      debugApkFileName: `YADDA-${tag}-debug.apk`,
      isExplicitTag: true,
    };
  }

  const parsedMap = new Map();
  for (const raw of existingTags) {
    const parsed = parseVersion(raw);
    if (parsed) {
      parsedMap.set(formatVersion(parsed), parsed);
    }
  }

  let candidate;
  if (parsedMap.size === 0) {
    candidate = { ...INITIAL_VERSION };
  } else {
    const sorted = Array.from(parsedMap.values()).sort(compareVersions);
    const highest = sorted[sorted.length - 1];
    candidate = nextVersion(highest);
    while (parsedMap.has(formatVersion(candidate))) {
      candidate = nextVersion(candidate);
    }
  }

  const tag = formatVersion(candidate);
  return {
    version: candidate,
    tag,
    versionName: tag,
    versionCode: toVersionCode(candidate),
    apkFileName: `YADDA-${tag}.apk`,
    debugApkFileName: `YADDA-${tag}-debug.apk`,
    isExplicitTag: false,
  };
}

async function fetchGitHubApiTags(repo, token) {
  if (!repo || !token) return [];
  const headers = {
    Accept: "application/vnd.github+json",
    Authorization: `Bearer ${token}`,
    "User-Agent": "YADDA-Release-Bot",
  };
  const found = [];

  for (const endpoint of ["tags", "releases"]) {
    let page = 1;
    while (page <= 10) {
      const url = `https://api.github.com/repos/${repo}/${endpoint}?per_page=100&page=${page}`;
      const res = await fetch(url, { headers });
      if (!res.ok) {
        throw new Error(`GitHub API (${endpoint}) sorgusu başarısız oldu: HTTP ${res.status}`);
      }
      const items = await res.json();
      if (!Array.isArray(items) || items.length === 0) break;
      for (const item of items) {
        const name = endpoint === "tags" ? item.name : item.tag_name;
        if (typeof name === "string" && name.trim()) {
          found.push(name.trim());
        }
      }
      if (items.length < 100) break;
      page += 1;
    }
  }
  return found;
}

function collectLocalGitTags() {
  try {
    const out = execSync("git tag --list", { encoding: "utf8" });
    return out
      .split(/\r?\n/)
      .map((s) => s.trim())
      .filter(Boolean);
  } catch {
    return [];
  }
}

async function main() {
  const githubRef = process.env.GITHUB_REF || "";
  const explicitTag = githubRef.startsWith("refs/tags/") ? githubRef.slice("refs/tags/".length) : "";
  const localTags = collectLocalGitTags();
  const apiTags = await fetchGitHubApiTags(process.env.GITHUB_REPOSITORY, process.env.GITHUB_TOKEN);
  const allTags = Array.from(new Set([...localTags, ...apiTags]));

  const release = computeNextRelease(allTags, explicitTag);

  if (!release.isExplicitTag && allTags.includes(release.tag)) {
    throw new Error(`Hesaplanan etiket zaten mevcut: ${release.tag}`);
  }

  console.log(`Mevcut geçerli etiketler: ${allTags.filter((t) => parseVersion(t)).join(", ") || "(yok)"}`);
  console.log(`Hedef sürüm: ${release.tag} (versionCode=${release.versionCode})`);

  const outputFile = process.env.GITHUB_OUTPUT;
  if (outputFile) {
    const lines = [
      `tag=${release.tag}`,
      `version_name=${release.versionName}`,
      `version_code=${release.versionCode}`,
      `apk_filename=${release.apkFileName}`,
      `debug_apk_filename=${release.debugApkFileName}`,
      `published_at=${new Date().toISOString().replace(/\.\d{3}Z$/, "Z")}`,
    ];
    appendFileSync(outputFile, lines.join("\n") + "\n", "utf8");
  }
}

if (process.argv[1] && import.meta.url === pathToFileURL(process.argv[1]).href) {
  main().catch((err) => {
    console.error("Sürüm hesaplama hatası:", err);
    process.exit(1);
  });
}
