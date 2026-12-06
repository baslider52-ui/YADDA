#!/usr/bin/env node
import { execFileSync } from "node:child_process";
import { mkdirSync, writeFileSync } from "node:fs";
import { dirname } from "node:path";
import { pathToFileURL } from "node:url";
import { compareVersions, parseVersion } from "./versioning.mjs";

export function formatMegabytes(bytes) {
  const num = Number(bytes);
  if (!Number.isFinite(num) || num <= 0) return "Bilinmiyor";
  return `${(num / (1024 * 1024)).toFixed(2)} MB`;
}

export function findPreviousVersionTag(tags, currentVersionName) {
  const currentParsed = parseVersion(currentVersionName);
  const candidates = [];
  for (const raw of tags) {
    const parsed = parseVersion(raw);
    if (!parsed) continue;
    if (currentParsed && compareVersions(parsed, currentParsed) >= 0) continue;
    candidates.push({ raw: raw.trim(), parsed });
  }
  if (candidates.length === 0) return null;
  candidates.sort((a, b) => compareVersions(a.parsed, b.parsed));
  return candidates[candidates.length - 1].raw;
}

export function categorizeCommits(commitSubjects) {
  const features = [];
  const fixes = [];
  const improvements = [];
  const seen = new Set();

  for (const rawSubject of commitSubjects) {
    const subject = String(rawSubject || "").trim();
    if (!subject) continue;
    const normalizedKey = subject.toLowerCase();
    if (seen.has(normalizedKey)) continue;
    seen.add(normalizedKey);

    // Skip empty/noise bot tags
    if (/^merge (pull request|branch)\b/i.test(subject)) continue;

    const clean = subject
      .replace(/^(feat|feature|fix|bugfix|refactor|perf|ci|chore|docs|style|test)(\([^)]+\))?:\s*/i, "")
      .trim();

    if (/^(fix|bugfix)(\(|:|\b)/i.test(subject) || /(düzelt|hata|çöz|kesil|taşıyor|imza|fix|bug)/i.test(subject)) {
      fixes.push(clean || subject);
    } else if (/^(feat|feature)(\(|:|\b)/i.test(subject) || /(yeni|ekle|özellik|otomatik|barkod|yapay zek)/i.test(subject)) {
      features.push(clean || subject);
    } else {
      improvements.push(clean || subject);
    }
  }

  return { features, fixes, improvements };
}

export function buildTurkishReleaseNotes({
  versionName,
  versionCode,
  apkFilename,
  apkSizeBytes,
  apkSha256,
  commits = [],
  previousTag = null,
}) {
  const { features, fixes, improvements } = categorizeCommits(commits);
  const lines = [];

  lines.push(`## YADDA ${versionName} – Güncelleme`);
  lines.push("");
  lines.push(`**Sürüm numarası:** \`${versionName}\` (\`versionCode: ${versionCode}\`)`);
  if (previousTag) {
    lines.push(`**Karşılaştırılan önceki sürüm:** \`${previousTag}\``);
  }
  lines.push("");

  if (features.length > 0) {
    lines.push("### Yenilikler");
    for (const item of features) lines.push(`- ${item}`);
    lines.push("");
  }

  if (improvements.length > 0) {
    lines.push("### İyileştirmeler");
    for (const item of improvements) lines.push(`- ${item}`);
    lines.push("");
  }

  if (fixes.length > 0) {
    lines.push("### Hata düzeltmeleri");
    for (const item of fixes) lines.push(`- ${item}`);
    lines.push("");
  }

  if (features.length === 0 && improvements.length === 0 && fixes.length === 0) {
    lines.push("### İyileştirmeler");
    lines.push(`- ${versionName} sürümü için kararlılık ve otomatik yayın kontrolleri tamamlandı.`);
    lines.push("");
  }

  lines.push("### APK indirme bilgisi");
  lines.push(`- **APK dosyası:** \`${apkFilename}\``);
  lines.push(`- **Dosya boyutu:** ${formatMegabytes(apkSizeBytes)}`);
  if (apkSha256) {
    lines.push(`- **SHA-256:** \`${apkSha256}\``);
  }
  lines.push("- **Kurulum:** Sayfanın altındaki **Assets** bölümünden `.apk` dosyasını indirebilir veya uygulama içindeki **Güncelleme Kontrolü** ekranından doğrudan yükleyebilirsiniz.");
  lines.push("");

  return lines.join("\n");
}

function readGitTags() {
  try {
    const out = execFileSync("git", ["tag", "--list"], {
      encoding: "utf8",
      stdio: ["ignore", "pipe", "pipe"],
    });
    return out.split(/\r?\n/).map((s) => s.trim()).filter(Boolean);
  } catch {
    return [];
  }
}

function readRealCommitSubjects(previousTag) {
  try {
    const args = previousTag
      ? ["log", `${previousTag}..HEAD`, "--no-merges", "--pretty=format:%s", "-n", "25"]
      : ["log", "--no-merges", "--pretty=format:%s", "-n", "12"];
    const out = execFileSync("git", args, {
      encoding: "utf8",
      stdio: ["ignore", "pipe", "pipe"],
    });
    return out.split(/\r?\n/).map((s) => s.trim()).filter(Boolean);
  } catch {
    return [];
  }
}

function main() {
  const versionName = process.env.VERSION_NAME || "";
  const versionCode = process.env.VERSION_CODE || "";
  const apkFilename = process.env.APK_FILENAME || `YADDA-${versionName}.apk`;
  const apkSizeBytes = Number(process.env.APK_SIZE_BYTES || 0);
  const apkSha256 = (process.env.APK_SHA256 || "").trim();
  const outputPath = process.env.OUTPUT_PATH || "dist-release/release-notes.md";

  if (!parseVersion(versionName)) {
    throw new Error(`Geçersiz VERSION_NAME: '${versionName}'`);
  }

  const tags = readGitTags();
  const previousTag = findPreviousVersionTag(tags, versionName);
  const commits = readRealCommitSubjects(previousTag);

  const markdown = buildTurkishReleaseNotes({
    versionName,
    versionCode,
    apkFilename,
    apkSizeBytes,
    apkSha256,
    commits,
    previousTag,
  });

  mkdirSync(dirname(outputPath), { recursive: true });
  writeFileSync(outputPath, markdown, "utf8");
  console.log(`Release açıklaması oluşturuldu: ${outputPath} (commit sayısı=${commits.length}, önceki etiket=${previousTag || "yok"})`);
}

if (process.argv[1] && import.meta.url === pathToFileURL(process.argv[1]).href) {
  main();
}
