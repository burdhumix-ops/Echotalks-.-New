#!/usr/bin/env node
import fs from "node:fs";
import path from "node:path";
import validator from "gltf-validator";

const target = process.argv[2] || path.resolve(process.cwd(), "app/src/main/assets/Ruby_Companion.glb");
const outJson = process.argv[3] || path.resolve(process.cwd(), "app/tools/ruby/ruby_gltf_validation_report.json");

const bytes = fs.readFileSync(target);
const report = await validator.validateBytes(new Uint8Array(bytes));
fs.writeFileSync(outJson, JSON.stringify(report, null, 2));

const numErrors = report?.issues?.numErrors ?? 0;
const numWarnings = report?.issues?.numWarnings ?? 0;
const numInfos = report?.issues?.numInfos ?? 0;
console.log(JSON.stringify({
  file: target,
  byteLength: bytes.length,
  mimeType: report.mimeType,
  validatorVersion: report.validatorVersion,
  numErrors,
  numWarnings,
  numInfos,
  info: report.info,
  issues: (report?.issues?.messages || []).slice(0, 15)
}, null, 2));

if (numErrors > 0) {
  process.exit(1);
}
