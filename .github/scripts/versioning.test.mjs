import test from "node:test";
import assert from "node:assert/strict";
import {
  MAX_MINOR,
  MAX_PATCH,
  compareVersions,
  computeNextRelease,
  formatVersion,
  nextTag,
  parseVersion,
} from "./versioning.mjs";

test("ilk sürüm v.1.0.0 olmalı ve eski v1.0.0 formatını yok saymalı", () => {
  assert.equal(computeNextRelease([]).tag, "v.1.0.0");
  assert.equal(computeNextRelease(["latest-build", "v1.0.0", "1.0.0"]).tag, "v.1.0.0");
  assert.equal(computeNextRelease([]).versionCode, 1);
});

test("kesin geçiş örneklerinin tamamı doğru çalışmalı", () => {
  const cases = [
    ["v.1.0.2", "v.1.0.3"],
    ["v.1.0.11", "v.1.0.12"],
    ["v.1.0.12", "v.1.1.0"],
    ["v.1.1.12", "v.1.2.0"],
    ["v.1.2.12", "v.1.3.0"],
    ["v.1.3.11", "v.1.3.12"],
    ["v.1.3.12", "v.2.0.0"],
    ["v.2.0.12", "v.2.1.0"],
    ["v.2.3.12", "v.3.0.0"],
  ];

  for (const [current, expected] of cases) {
    assert.equal(nextTag(current), expected, `${current} -> ${expected}`);
    assert.equal(computeNextRelease([current]).tag, expected);
  }
  assert.equal(computeNextRelease(["v.1.0.2"]).versionCode, 4);
});

test("sayısal karşılaştırma yapılmalı (v.1.0.10 > v.1.0.9 > v.1.0.2)", () => {
  const unordered = ["v.1.0.2", "v.1.0.9", "v.1.0.10", "v.1.0.1"];
  const next = computeNextRelease(unordered);
  assert.equal(next.tag, "v.1.0.11");

  const acrossMinor = ["v.1.0.12", "v.1.1.2", "v.1.1.10", "v.1.0.9"];
  assert.equal(computeNextRelease(acrossMinor).tag, "v.1.1.11");
});

test("sınırlar korunmalı ve 200 ardışık yayında tekrar eden etiket üretilmemeli", () => {
  const seen = new Set();
  const seenCodes = new Set();

  for (let i = 0; i < 200; i++) {
    const next = computeNextRelease(Array.from(seen));
    assert.ok(!seen.has(next.tag), `Tekrar eden etiket: ${next.tag}`);
    assert.ok(!seenCodes.has(next.versionCode), `Tekrar eden versionCode: ${next.versionCode}`);
    assert.match(next.tag, /^v\.\d+\.\d+\.\d+$/);
    assert.ok(!/^v\d/.test(next.tag), `Yasaklı format: ${next.tag}`);
    assert.ok(next.version.minor <= MAX_MINOR);
    assert.ok(next.version.patch <= MAX_PATCH);
    assert.equal(next.apkFileName, `YADDA-${next.tag}.apk`);

    seen.add(next.tag);
    seenCodes.add(next.versionCode);
  }

  // 52 * 3 = 156 -> v.4.0.0 is reached around i=156; v.2.0.0 is index 52
  assert.ok(seen.has("v.1.3.12"));
  assert.ok(seen.has("v.2.0.0"));
  assert.ok(seen.has("v.3.0.0"));
});

test("açık etiket gönderiminde çift artırım yapılmamalı, geçersiz format reddedilmeli", () => {
  const explicit = computeNextRelease(["v.1.3.11"], "v.1.3.12");
  assert.equal(explicit.tag, "v.1.3.12");
  assert.equal(explicit.versionCode, 52);

  assert.throws(() => nextTag("v1.0.0"));
  assert.throws(() => nextTag("v.1.4.0"));
  assert.throws(() => nextTag("v.1.0.13"));
  assert.throws(() => computeNextRelease([], "v1.0.0"));
  assert.equal(parseVersion("v1.0.0"), null);
  assert.equal(parseVersion("v.1.4.0"), null);
  assert.equal(parseVersion("v.1.0.13"), null);
  assert.ok(compareVersions(parseVersion("v.2.0.0"), parseVersion("v.1.3.12")) > 0);
  assert.equal(formatVersion({ major: 2, minor: 0, patch: 0 }), "v.2.0.0");
});
