import test from "node:test";
import assert from "node:assert/strict";
import {
  buildTurkishReleaseNotes,
  categorizeCommits,
  findPreviousVersionTag,
  formatMegabytes,
} from "./release-notes.mjs";

test("önceki sürüm etiketini sayısal sıraya göre doğru seçmeli", () => {
  const tags = ["v.1.0.2", "v.1.0.10", "v.1.0.11", "latest-build", "v.1.0.12"];
  assert.equal(findPreviousVersionTag(tags, "v.1.0.12"), "v.1.0.11");
  assert.equal(findPreviousVersionTag(tags, "v.1.1.0"), "v.1.0.12");
  assert.equal(findPreviousVersionTag([], "v.1.0.0"), null);
});

test("gerçek commit mesajlarını Yenilikler, İyileştirmeler ve Hata düzeltmeleri olarak ayırmalı", () => {
  const result = categorizeCommits([
    "fix: AI son kontrol buton taşmasını düzelt",
    "feat: kamerayla barkod tarama eklendi",
    "ci: keystore doğrulama adımları iyileştirildi",
    "Merge pull request #12 from baslider52-ui/feature",
  ]);
  assert.deepEqual(result.fixes, ["AI son kontrol buton taşmasını düzelt"]);
  assert.deepEqual(result.features, ["kamerayla barkod tarama eklendi"]);
  assert.deepEqual(result.improvements, ["keystore doğrulama adımları iyileştirildi"]);
});

test("Türkçe Release açıklaması sürüm ve APK indirme bilgilerini doğru içermeli", () => {
  const notes = buildTurkishReleaseNotes({
    versionName: "v.1.0.3",
    versionCode: "4",
    apkFilename: "YADDA-v.1.0.3.apk",
    apkSizeBytes: 46 * 1024 * 1024,
    apkSha256: "abc123",
    commits: ["fix: Release APK imza sertifika doğrulaması düzeltildi"],
    previousTag: "v.1.0.2",
  });
  assert.match(notes, /## YADDA v\.1\.0\.3 – Güncelleme/);
  assert.match(notes, /\*\*Sürüm numarası:\*\* `v\.1\.0\.3` \(`versionCode: 4`\)/);
  assert.match(notes, /### Hata düzeltmeleri/);
  assert.match(notes, /### APK indirme bilgisi/);
  assert.match(notes, /YADDA-v\.1\.0\.3\.apk/);
  assert.match(notes, /46\.00 MB/);
  assert.equal(formatMegabytes(0), "Bilinmiyor");
});
