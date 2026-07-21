#!/usr/bin/env node

import { createRequire } from "node:module";
import { readFileSync } from "node:fs";

const require = createRequire(import.meta.url);

function readLocalProperties() {
  const text = readFileSync("local.properties", "utf8");
  return Object.fromEntries(
    text
      .split(/\r?\n/)
      .map((line) => line.trim())
      .filter((line) => line && !line.startsWith("#") && line.includes("="))
      .map((line) => {
        const index = line.indexOf("=");
        return [line.slice(0, index).trim(), line.slice(index + 1).trim()];
      }),
  );
}

function parseArgs(argv) {
  const args = {
    users: ["a1", "a2"],
    createUsers: true,
    expireSeconds: 24 * 60 * 60,
  };
  for (let index = 0; index < argv.length; index += 1) {
    const arg = argv[index];
    if (arg === "--no-create") args.createUsers = false;
    if (arg === "--users") args.users = argv[++index].split(",").map((value) => value.trim()).filter(Boolean);
    if (arg === "--expire") args.expireSeconds = Number(argv[++index]);
  }
  return args;
}

function loadChatTokenBuilder() {
  try {
    const tokenPackage = require("agora-token");
    const builder = tokenPackage.ChatTokenBuilder ?? tokenPackage.default?.ChatTokenBuilder;
    if (!builder?.buildUserToken) {
      throw new Error("agora-token does not export ChatTokenBuilder.buildUserToken");
    }
    return builder;
  } catch (error) {
    throw new Error(
      `Install dependencies first with: npm install\nOriginal error: ${error.message}`,
    );
  }
}

async function requestJson(url, options) {
  let response;
  try {
    response = await fetch(url, options);
  } catch (error) {
    throw new Error(`Request failed for ${url}: ${error.message}`);
  }
  const text = await response.text();
  let body;
  try {
    body = text ? JSON.parse(text) : {};
  } catch {
    body = { raw: text };
  }
  return { ok: response.ok, status: response.status, body };
}

async function createUser({ baseUrl, appToken, username }) {
  const result = await requestJson(`${baseUrl}/users`, {
    method: "POST",
    headers: {
      Authorization: `Bearer ${appToken}`,
      "Content-Type": "application/json",
    },
    body: JSON.stringify({ username }),
  });

  const responseText = JSON.stringify(result.body);
  if (result.ok || responseText.includes("duplicate_unique_property_exists")) {
    return { created: result.ok, alreadyExists: !result.ok };
  }

  throw new Error(`Create user ${username} failed (${result.status}): ${responseText}`);
}

function buildAppToken(ChatTokenBuilder, appId, appCertificate, expireSeconds) {
  if (ChatTokenBuilder.buildAppToken) {
    return ChatTokenBuilder.buildAppToken(appId, appCertificate, expireSeconds);
  }
  if (ChatTokenBuilder.buildAppTokenWithUserAccount) {
    return ChatTokenBuilder.buildAppTokenWithUserAccount(appId, appCertificate, expireSeconds);
  }
  throw new Error("agora-token does not expose a Chat app token builder");
}

async function main() {
  const args = parseArgs(process.argv.slice(2));
  const properties = readLocalProperties();
  const appId = properties.AGORA_APP_ID;
  const appCertificate = properties.AGORA_APP_CERT;
  const appKey = properties.AGORA_CHAT_APP_KEY;
  const restHost = properties.AGORA_CHAT_REST_HOST || "a61.chat.agora.io";

  if (!appId || !appCertificate || !appKey) {
    throw new Error("local.properties must contain AGORA_APP_ID, AGORA_APP_CERT, and AGORA_CHAT_APP_KEY");
  }
  if (!appKey.includes("#")) {
    throw new Error("AGORA_CHAT_APP_KEY must look like org#app");
  }

  const [orgName, appName] = appKey.split("#");
  const baseUrl = `https://${restHost}/${orgName}/${appName}`;
  const ChatTokenBuilder = loadChatTokenBuilder();
  const userTokens = args.users.map((userId) => ({
    userId,
    token: ChatTokenBuilder.buildUserToken(appId, appCertificate, userId, args.expireSeconds),
  }));

  if (args.createUsers) {
    const appToken = buildAppToken(ChatTokenBuilder, appId, appCertificate, args.expireSeconds);
    for (const { userId } of userTokens) {
      const result = await createUser({ baseUrl, appToken, username: userId });
      console.log(`${userId}: ${result.alreadyExists ? "already exists" : "created"}`);
    }
  }

  console.log("\nPaste these into the Android sample with auth mode = Token:\n");
  for (const { userId, token } of userTokens) {
    console.log(`User ID: ${userId}`);
    console.log(`User token: ${token}`);
    console.log("");
  }
}

main().catch((error) => {
  console.error(error.message);
  process.exit(1);
});
