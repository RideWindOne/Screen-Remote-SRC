#!/usr/bin/env node

import { spawn, spawnSync } from "node:child_process";
import crypto from "node:crypto";
import { existsSync, mkdirSync, readFileSync, writeFileSync } from "node:fs";
import { homedir } from "node:os";
import path from "node:path";
import process from "node:process";

const ZERO_SHA = "0".repeat(40);
const REVIEW_MARKER = "Screen-Remote-Review: confirmed";
const CLAUDE_MODEL = process.env.CLAUDE_MODEL || "claude-haiku-5-5";
const APP_REPOSITORY = "XRSec/Screen-Remote-src";
const ROOT_REPOSITORY = "XRSec/Screen-Remote";
const ANDROID_WIKI_DIRECTORY = "wiki-android";
const STATE_DIR_NAME = "claude-pre-push";

function getClaudeEnv() {
  const env = { ...process.env };
  try {
    const settingsPath = path.join(homedir(), ".claude", "settings.json");
    if (existsSync(settingsPath)) {
      const settings = JSON.parse(readFileSync(settingsPath, "utf8"));
      if (settings.env) {
        for (const [k, v] of Object.entries(settings.env)) {
          if (!env[k] || k.startsWith("ANTHROPIC_")) {
            env[k] = v;
          }
        }
      }
    }
  } catch {}
  return env;
}

function run(cwd, args) {
  const result = spawnSync(args[0], args.slice(1), {
    cwd,
    env: getClaudeEnv(),
    encoding: "utf8",
    maxBuffer: 64 * 1024 * 1024,
    stdio: ["ignore", "pipe", "pipe"],
  });
  return [result.status ?? 1, `${result.stdout ?? ""}${result.stderr ?? ""}`.trim()];
}

function runStreaming(cwd, args, onOutput) {
  return new Promise((resolve) => {
    let combinedOutput = "";
    const child = spawn(args[0], args.slice(1), {
      cwd,
      env: getClaudeEnv(),
      stdio: ["ignore", "pipe", "pipe"],
    });
    child.stdout.on("data", (chunk) => {
      process.stdout.write(chunk);
      const text = chunk.toString("utf8");
      combinedOutput += text;
      onOutput?.(text);
    });
    child.stderr.on("data", (chunk) => {
      process.stderr.write(chunk);
      const text = chunk.toString("utf8");
      combinedOutput += text;
      onOutput?.(text);
    });
    child.on("error", (error) => {
      console.error(`无法启动 ${args[0]}：${error.message}`);
      resolve([1, combinedOutput]);
    });
    child.on("close", (code) => resolve([code ?? 1, combinedOutput]));
  });
}

function git(repo, ...args) {
  const [code, output] = run(repo, ["git", ...args]);
  if (code !== 0) throw new Error(output || `git ${args.join(" ")} failed`);
  return output;
}

function githubRepositorySlug(url) {
  const normalized = url.trim().replace(/\/+$/, "");
  const match = normalized.match(/github\.com(?::\d+)?[/:]([^/]+\/[^/]+?)(?:\.git)?$/i);
  return match?.[1] ?? "";
}

function assertRepositoryTarget(appRepo) {
  const origin = git(appRepo, "remote", "get-url", "origin");
  const actual = githubRepositorySlug(origin);
  if (actual.toLowerCase() !== APP_REPOSITORY.toLowerCase()) {
    throw new Error(`repository target mismatch: expected ${APP_REPOSITORY}, got ${actual || origin}`);
  }
}

function parseRefUpdates(text) {
  const branches = text.split("\n").map((line) => line.trim().split(/\s+/)).filter((fields) => fields.length === 4 && fields[0].startsWith("refs/heads/") && fields[1] !== ZERO_SHA);
  if (!branches.length) return null;
  if (branches.length !== 1) throw new Error("一次只 push 一个分支，才能生成唯一的代码摘要和 commit message");
  return branches[0];
}

function resolveBase(appRepo, remoteName, remoteRef, remoteSha, localSha) {
  if (remoteSha !== ZERO_SHA) {
    git(appRepo, "cat-file", "-e", `${remoteSha}^{commit}`);
    return remoteSha;
  }
  const branch = remoteRef.replace(/^refs\/heads\//, "");
  const [code, trackingSha] = run(appRepo, ["git", "rev-parse", "--verify", `refs/remotes/${remoteName}/${branch}^{commit}`]);
  if (code === 0 && trackingSha) return trackingSha;
  return git(appRepo, "rev-parse", `${localSha}^`);
}

function repoStatus(repo) {
  return git(repo, "status", "--porcelain");
}

function showMessage(messagePath) {
  console.log("\nClaude 生成的 commit message：");
  console.log("─".repeat(60));
  console.log(readFileSync(messagePath, "utf8").trimEnd());
  console.log("─".repeat(60));
  console.log(`消息文件：${messagePath}`);
}

function readJson(file) {
  if (!existsSync(file)) return null;
  try {
    return JSON.parse(readFileSync(file, "utf8"));
  } catch {
    return null;
  }
}

function isCompleteResult(result) {
  return result
    && typeof result.commit_subject === "string"
    && typeof result.commit_body === "string"
    && ["updated", "no_update", "blocked"].includes(result.wiki_action)
    && Array.isArray(result.wiki_pages)
    && typeof result.wiki_reason === "string"
    && typeof result.change_summary === "string";
}

function withoutReviewMarker(text) {
  return text
    .split(/\r?\n/)
    .filter((line) => line.trim() !== REVIEW_MARKER)
    .join("\n")
    .trim();
}

function extractResultJson(text) {
  if (!text) return null;
  const jsonBlockMatch = text.match(/```(?:json)?\s*(\{[\s\S]*?\})\s*```/);
  if (jsonBlockMatch) {
    try {
      const parsed = JSON.parse(jsonBlockMatch[1]);
      if (isCompleteResult(parsed)) return parsed;
    } catch {}
  }
  const match = text.match(/\{[\s\S]*?"commit_subject"[\s\S]*?"wiki_action"[\s\S]*?\}/);
  if (match) {
    try {
      const parsed = JSON.parse(match[0]);
      if (isCompleteResult(parsed)) return parsed;
    } catch {}
  }
  return null;
}

function buildClaudeArgs({ appRepo, dadbRepo, skillDir, sessionId, isResume, prompt }) {
  const args = [
    "claude",
    "-p",
    "--model", CLAUDE_MODEL,
    "--dangerously-skip-permissions",
  ];
  if (isResume) {
    args.push("--resume", sessionId);
  } else {
    args.push("--session-id", sessionId);
  }
  args.push(
    "--add-dir", appRepo,
    "--add-dir", dadbRepo,
    "--add-dir", skillDir,
    "--",
    prompt
  );
  return args;
}

function finishReview(result, { contextPath, messagePath }) {
  if (!isCompleteResult(result)) throw new Error("Claude pre-push 未生成有效结果");
  if (result.wiki_action === "blocked") throw new Error(result.wiki_reason);

  const subject = withoutReviewMarker(result.commit_subject);
  const body = withoutReviewMarker(result.commit_body);
  if (!subject) throw new Error("Claude 生成的 commit subject 仅包含确认标记");
  writeFileSync(messagePath, `${subject}${body ? `\n\n${body}` : ""}\n\n${REVIEW_MARKER}\n`);

  showMessage(messagePath);
  console.log(`\nWiki decision: ${result.wiki_action} — ${result.wiki_reason}`);
  if (result.wiki_pages.length) console.log(`Wiki pages: ${result.wiki_pages.join(", ")}`);
  writeFileSync(contextPath, "");
}

async function resumeInterruptedReview() {
  const appRepo = path.resolve(git(process.cwd(), "rev-parse", "--show-toplevel"));
  assertRepositoryTarget(appRepo);
  const outer = path.dirname(appRepo);
  const wikiRepo = path.join(outer, "external", ANDROID_WIKI_DIRECTORY);
  const dadbRepo = path.join(outer, "external", "dadb");
  const skillDir = path.join(appRepo, ".agents", "skills", "screen-remote-engineering");
  const stateDir = path.resolve(appRepo, git(appRepo, "rev-parse", "--git-path", STATE_DIR_NAME));
  const piStateDir = path.resolve(appRepo, git(appRepo, "rev-parse", "--git-path", "pi-pre-push"));
  const legacyStateDir = path.resolve(appRepo, git(appRepo, "rev-parse", "--git-path", "codex-pre-push"));
  const activeStateDir = existsSync(path.join(stateDir, "review-context.json"))
    ? stateDir
    : existsSync(path.join(piStateDir, "review-context.json"))
      ? piStateDir
      : legacyStateDir;

  const messagePath = path.join(activeStateDir, "commit-message.txt");
  const resultPath = path.join(activeStateDir, "result.json");
  const contextPath = path.join(activeStateDir, "review-context.json");
  const context = readJson(contextPath);

  if (context?.status !== "running" || !context.base_sha || !context.local_sha || !context.dadb_sha || !context.session_id) {
    throw new Error("没有可恢复的 pre-push Wiki 审读任务");
  }
  if (git(appRepo, "rev-parse", "HEAD") !== context.local_sha) {
    throw new Error("当前 HEAD 已变化；请直接再次 git push，让 hook 审读新的提交范围");
  }
  if (!existsSync(path.join(skillDir, "SKILL.md")) || !existsSync(path.join(wikiRepo, ".git")) || !existsSync(path.join(dadbRepo, ".git"))) {
    throw new Error("outer project, Android skill, external/wiki-android, or external/dadb repository not found");
  }
  git(dadbRepo, "cat-file", "-e", `${context.dadb_sha}^{commit}`);

  const [claudeCode] = run(appRepo, ["claude", "--version"]);
  if (claudeCode !== 0) throw new Error("找不到 claude CLI");

  const resumePrompt = `Continue the interrupted Screen-Remote pre-push review for app range ${context.base_sha}..${context.local_sha} and locked dadb commit ${context.dadb_sha}^..${context.dadb_sha}. Reuse the context and tool results already present in this session instead of restarting the review. Inspect the existing Wiki working-tree changes, finish any incomplete bilingual updates, and return the required structured result. Keep ${appRepo} and ${dadbRepo} read-only and write only inside ${wikiRepo}. Ignore uncommitted app and dadb changes. Write commit_subject and commit_body in English without the ${REVIEW_MARKER} trailer.\n\n`
    + `CRITICAL REQUIREMENT - RESULT OUTPUT:\n`
    + `When finished, use the write tool to write your final structured JSON result to:\n`
    + `${resultPath}\n\n`
    + `The JSON must strictly follow this structure:\n`
    + `{\n`
    + `  "commit_subject": "<imperative English commit subject, max 72 chars, NO trailer>",\n`
    + `  "commit_body": "<concrete English commit body, NO trailer>",\n`
    + `  "wiki_action": "updated" | "no_update" | "blocked",\n`
    + `  "wiki_pages": ["<relative/path/to/page.md>"],\n`
    + `  "wiki_reason": "<concrete explanation of wiki action>",\n`
    + `  "change_summary": "<concise summary of reviewed changes>"\n`
    + `}\n`
    + `Also output the JSON in your final message as a markdown json code block.`;

  writeFileSync(resultPath, "");
  console.log("\n▶ 正在恢复上次中断的 Claude pre-push 审读");
  console.log(`  范围：${context.base_sha.slice(0, 12)}..${context.local_sha.slice(0, 12)}`);
  console.log(`  dadb：${context.dadb_sha.slice(0, 12)}^..${context.dadb_sha.slice(0, 12)}`);
  console.log(`  模型配置：${CLAUDE_MODEL}`);
  console.log(`  Repository target：${APP_REPOSITORY}`);
  console.log(`  Root pointer：${ROOT_REPOSITORY}`);
  console.log(`  Session：${context.session_id}`);
  console.log(`  Wiki：${wikiRepo}\n`);

  const claudeArgs = buildClaudeArgs({
    appRepo,
    dadbRepo,
    skillDir,
    sessionId: context.session_id,
    isResume: true,
    prompt: resumePrompt,
  });

  const [code, streamedOutput] = await runStreaming(wikiRepo, claudeArgs);
  let result = readJson(resultPath);
  if (!isCompleteResult(result)) {
    const extracted = extractResultJson(streamedOutput);
    if (isCompleteResult(extracted)) {
      writeFileSync(resultPath, `${JSON.stringify(extracted, null, 2)}\n`);
      result = extracted;
    }
  }

  finishReview(result, { contextPath, messagePath });
  if (code !== 0) console.warn("\n警告：Claude 返回非零状态，但已生成有效结果；继续处理本次结果。");
  console.log("\n恢复完成。请检查 Wiki 和生成的 commit message；该命令不会执行 git push。");
  return 0;
}

async function main() {
  if (process.argv[2] === "--resume") return resumeInterruptedReview();
  if (process.argv.length < 4) {
    console.error("usage: screen_remote_pre_push.mjs <remote-name> <remote-url>");
    return 2;
  }
  const remoteName = process.argv[2];
  const updates = parseRefUpdates(readFileSync(0, "utf8"));
  if (!updates) return 0;
  const [, localSha, remoteRef, remoteSha] = updates;
  const appRepo = path.resolve(git(process.cwd(), "rev-parse", "--show-toplevel"));
  assertRepositoryTarget(appRepo);
  const commitMessage = git(appRepo, "show", "-s", "--format=%B", localSha);
  if (commitMessage.split("\n").some((line) => line.trim() === REVIEW_MARKER)) {
    console.log(`已检测到 ${REVIEW_MARKER}，允许本次 push。`);
    return 0;
  }
  const outer = path.dirname(appRepo);
  const wikiRepo = path.join(outer, "external", ANDROID_WIKI_DIRECTORY);
  const dadbRepo = path.join(outer, "external", "dadb");
  const skillDir = path.join(appRepo, ".agents", "skills", "screen-remote-engineering");
  if (!existsSync(path.join(skillDir, "SKILL.md")) || !existsSync(path.join(wikiRepo, ".git")) || !existsSync(path.join(dadbRepo, ".git"))) throw new Error("outer project, Android skill, external/wiki-android, or external/dadb repository not found");

  const baseSha = resolveBase(appRepo, remoteName, remoteRef, remoteSha, localSha);
  const dadbSha = git(dadbRepo, "rev-parse", "HEAD");
  git(dadbRepo, "cat-file", "-e", `${dadbSha}^{commit}`);
  const outgoingCount = Number(git(appRepo, "rev-list", "--count", `${baseSha}..${localSha}`));
  if (outgoingCount === 0) return 0;

  const gitPathRaw = git(appRepo, "rev-parse", "--git-path", STATE_DIR_NAME);
  const stateDir = path.resolve(appRepo, gitPathRaw);
  mkdirSync(stateDir, { recursive: true });
  const messagePath = path.join(stateDir, "commit-message.txt");
  const resultPath = path.join(stateDir, "result.json");
  const contextPath = path.join(stateDir, "review-context.json");
  const piContextPath = path.resolve(appRepo, git(appRepo, "rev-parse", "--git-path", "pi-pre-push/review-context.json"));
  const legacyContextPath = path.resolve(appRepo, git(appRepo, "rev-parse", "--git-path", "codex-pre-push/review-context.json"));
  const existingContext = readJson(contextPath) || readJson(piContextPath) || readJson(legacyContextPath);
  if (existingContext?.status === "running"
      && existingContext.base_sha === baseSha
      && existingContext.local_sha === localSha
      && existingContext.session_id) {
    console.error(`检测到同一提交范围的中断任务，请运行：make -C ${outer} wiki-resume`);
    return 1;
  }

  if (process.env.SCREEN_REMOTE_PRE_PUSH_TEST === "1") {
    console.log(`self-test: would analyze app ${baseSha.slice(0, 12)}..${localSha.slice(0, 12)} (${outgoingCount} commits) and dadb ${dadbSha.slice(0, 12)}^..${dadbSha.slice(0, 12)}`);
    return 0;
  }
  if (repoStatus(appRepo)) {
    console.error("push 已暂停：当前 Screen-Remote 仓库有未提交修改，无法安全同步。");
    return 1;
  }
  if (repoStatus(dadbRepo)) {
    console.error("push 已暂停：外层 external/dadb 有未提交修改，无法安全同步。");
    return 1;
  }
  const [claudeCode] = run(appRepo, ["claude", "--version"]);
  if (claudeCode !== 0) throw new Error("找不到 claude CLI");

  const skillPath = path.join(skillDir, "SKILL.md");
  const wikiSyncPath = path.join(skillDir, "references", "wiki-sync.md");
  const prompt = `Use $screen-remote-engineering by reading ${skillPath} and ${wikiSyncPath} completely.\n\n`
    + `This task was triggered by a human git push from the Screen-Remote app subrepository.\n`
    + `Treat ${appRepo} and ${dadbRepo} as read-only source repositories. Run app Git commands with git -C ${appRepo} and dadb Git commands with git -C ${dadbRepo}. Your only writable project directory is the Wiki repository at ${wikiRepo}.\n`
    + `Analyze exactly the committed app range ${baseSha}..${localSha} in ${appRepo}. It currently contains ${outgoingCount} outgoing commit(s), which the developer may squash after receiving your message.\n`
    + `Also inspect exactly the latest committed dadb range ${dadbSha}^..${dadbSha}. Ignore uncommitted app and dadb changes and do not compare dadb against a remote branch. Use dadb as dependency evidence for Wiki behavior and integration boundaries, but do not include unrelated dadb-only work in the Screen Remote app commit message.\n`
    + `Do not use existing commit messages as your summary source.\n`
    + `Read changed hunks, relevant contracts, and nearby tests. When documented knowledge changes, update complete Chinese/English page pairs only in ${wikiRepo}; preserve established readable filenames and reciprocal language links. Never create wiki pages inside the Screen-Remote app repository.\n`
    + `Do not run git rebase, commit, amend, reset, push, or modify files outside wiki.\n`
    + `Return the requested structured result, including an English app commit message derived from the app code.\n`
    + `Write commit_subject and commit_body in English only. Do not include the ${REVIEW_MARKER} trailer in either field; the hook appends it exactly once.\n\n`
    + `CRITICAL REQUIREMENT - RESULT OUTPUT:\n`
    + `When your review and any necessary wiki modifications are finished, you MUST use the write tool to write your final structured JSON result to the absolute path:\n`
    + `${resultPath}\n\n`
    + `The JSON written to ${resultPath} must strictly follow this structure:\n`
    + `{\n`
    + `  "commit_subject": "<imperative English commit subject, max 72 chars, NO trailer>",\n`
    + `  "commit_body": "<concrete English commit body, NO trailer>",\n`
    + `  "wiki_action": "updated" | "no_update" | "blocked",\n`
    + `  "wiki_pages": ["<relative/path/to/page.md>"],\n`
    + `  "wiki_reason": "<concrete explanation of wiki action>",\n`
    + `  "change_summary": "<concise summary of reviewed app changes>"\n`
    + `}\n`
    + `Also output the JSON in your final message as a markdown json code block.`;

  const sessionId = crypto.randomUUID();
  writeFileSync(contextPath, `${JSON.stringify({
    base_sha: baseSha,
    local_sha: localSha,
    dadb_sha: dadbSha,
    model: CLAUDE_MODEL,
    session_id: sessionId,
    status: "running",
  }, null, 2)}\n`);
  writeFileSync(resultPath, "");
  console.log("\n▶ Claude pre-push 审读已启动");
  console.log(`  范围：${baseSha.slice(0, 12)}..${localSha.slice(0, 12)}（${outgoingCount} commits）`);
  console.log(`  dadb：${dadbSha.slice(0, 12)}^..${dadbSha.slice(0, 12)}`);
  console.log(`  模型配置：${CLAUDE_MODEL}`);
  console.log(`  Repository target：${APP_REPOSITORY}`);
  console.log(`  Root pointer：${ROOT_REPOSITORY}`);
  console.log(`  Session：${sessionId}`);
  console.log(`  Wiki：${wikiRepo}`);
  console.log(`  若任务中断：make -C ${outer} wiki-resume`);
  console.log("  以下为 Claude 实时输出：\n");

  const claudeArgs = buildClaudeArgs({
    appRepo,
    dadbRepo,
    skillDir,
    sessionId,
    isResume: false,
    prompt,
  });

  const [code, streamedOutput] = await runStreaming(wikiRepo, claudeArgs);
  let result = readJson(resultPath);
  if (!isCompleteResult(result)) {
    const extracted = extractResultJson(streamedOutput);
    if (isCompleteResult(extracted)) {
      writeFileSync(resultPath, `${JSON.stringify(extracted, null, 2)}\n`);
      result = extracted;
    }
  }

  finishReview(result, { contextPath, messagePath });
  if (code !== 0) console.warn("\n警告：Claude 返回非零状态，但已生成有效结果；继续处理本次结果。");

  console.log(`\n请先 rebase/squash，然后编辑上述 message（保留最后的 ${REVIEW_MARKER}）。`);
  console.log(`可从文件采用：git commit --amend -F ${messagePath}`);
  console.error("本次 push 已暂停；完成整理后再次 push，由 hook 做最终确认。");
  return 1;
}

try {
  process.exitCode = await main();
} catch (error) {
  console.error(`push 已暂停：${error.message}`);
  process.exitCode = 1;
}
