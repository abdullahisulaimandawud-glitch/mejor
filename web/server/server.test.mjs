import test, { after, before } from "node:test";
import assert from "node:assert/strict";
import { createApp } from "../dist-server/app.js";

let server;
let baseUrl = "";

before(async () => {
  const app = createApp();
  await new Promise((resolve) => {
    server = app.listen(0, "127.0.0.1", () => {
      const addr = server.address();
      baseUrl = `http://127.0.0.1:${addr.port}`;
      resolve();
    });
  });
});

after(async () => {
  if (server) {
    await new Promise((resolve) => server.close(resolve));
  }
});

test("GET /api/health returns Cloud Run readiness payload", async () => {
  const res = await fetch(`${baseUrl}/api/health`);
  assert.equal(res.status, 200);
  const body = await res.json();
  assert.equal(body.ok, true);
  assert.equal(body.service, "free-hausa-ai-chat-video-generator");
});

test("GET /api/public-config never leaks server-side secret API keys", async () => {
  const prevGemini = process.env.GEMINI_API_KEY;
  process.env.GEMINI_API_KEY = "super-secret-test-key";
  try {
    const res = await fetch(`${baseUrl}/api/public-config`);
    assert.equal(res.status, 200);
    const raw = await res.text();
    assert.ok(!raw.includes("super-secret-test-key"));
    const body = JSON.parse(raw);
    assert.equal(
      body.databaseId,
      "ai-studio-android-hausaaiv-fdb1432b-35ed-40e6-9231-477dfbad6069"
    );
  } finally {
    if (prevGemini === undefined) delete process.env.GEMINI_API_KEY;
    else process.env.GEMINI_API_KEY = prevGemini;
  }
});

test("GET /api/providers/status reflects server env availability accurately", async () => {
  const prevGemini = process.env.GEMINI_API_KEY;
  const prevKling = process.env.KLING_API_URL;
  delete process.env.GEMINI_API_KEY;
  delete process.env.KLING_API_URL;
  try {
    const res = await fetch(`${baseUrl}/api/providers/status`);
    assert.equal(res.status, 200);
    const body = await res.json();
    assert.equal(body.providers.length, 6);
    const gemini = body.providers.find((p) => p.id === "gemini");
    const kling = body.providers.find((p) => p.id === "kling");
    assert.equal(gemini.status, "BACKEND_REQUIRED");
    assert.equal(kling.status, "BACKEND_REQUIRED");
  } finally {
    if (prevGemini !== undefined) process.env.GEMINI_API_KEY = prevGemini;
    if (prevKling !== undefined) process.env.KLING_API_URL = prevKling;
  }
});

test("AI endpoints fail honestly with 503 when GEMINI_API_KEY is unset and validate inputs when set", async () => {
  const prevGemini = process.env.GEMINI_API_KEY;
  delete process.env.GEMINI_API_KEY;
  try {
    const chatRes = await fetch(`${baseUrl}/api/chat/stream`, {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ message: "Sannu" }),
    });
    assert.equal(chatRes.status, 503);

    const imgRes = await fetch(`${baseUrl}/api/image/generate`, {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ prompt: "Kano palace" }),
    });
    assert.equal(imgRes.status, 503);

    const storyRes = await fetch(`${baseUrl}/api/video/storyboard`, {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ prompt: "Kano drama" }),
    });
    assert.equal(storyRes.status, 503);

    const editRes = await fetch(`${baseUrl}/api/video/edit-plan`, {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ videoDescription: "Intro scene" }),
    });
    assert.equal(editRes.status, 503);

    const musicRes = await fetch(`${baseUrl}/api/music/compose`, {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ prompt: "Hausa Afrobeats anthem" }),
    });
    assert.equal(musicRes.status, 503);

    const lyricsRes = await fetch(`${baseUrl}/api/music/lyrics`, {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ topic: "Kano celebration" }),
    });
    assert.equal(lyricsRes.status, 503);
  } finally {
    if (prevGemini !== undefined) process.env.GEMINI_API_KEY = prevGemini;
  }

  // Input validation check with synthetic key (no external network call triggered)
  process.env.GEMINI_API_KEY = "dummy-key-for-validation";
  try {
    const badChat = await fetch(`${baseUrl}/api/chat/stream`, {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ message: "   ", capability: "WEB_SEARCH" }),
    });
    assert.equal(badChat.status, 400);

    const badPdfChat = await fetch(`${baseUrl}/api/chat/stream`, {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ message: "", capability: "GENERATE_PDF" }),
    });
    assert.equal(badPdfChat.status, 400);

    const badImg = await fetch(`${baseUrl}/api/image/generate`, {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ prompt: "" }),
    });
    assert.equal(badImg.status, 400);

    const badMusic = await fetch(`${baseUrl}/api/music/compose`, {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ prompt: "", customTitle: "", customLyrics: "", styleTags: "" }),
    });
    assert.equal(badMusic.status, 400);

    const badLyrics = await fetch(`${baseUrl}/api/music/lyrics`, {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ topic: "  " }),
    });
    assert.equal(badLyrics.status, 400);
  } finally {
    if (prevGemini === undefined) delete process.env.GEMINI_API_KEY;
    else process.env.GEMINI_API_KEY = prevGemini;
  }
});

test("External video/music adapters return honest 503 setup guides when unconfigured", async () => {
  const prevKling = process.env.KLING_API_URL;
  const prevRunway = process.env.RUNWAY_API_URL;
  const prevLyria = process.env.LYRIA_API_URL;
  delete process.env.KLING_API_URL;
  delete process.env.RUNWAY_API_URL;
  delete process.env.LYRIA_API_URL;

  try {
    const klingRes = await fetch(`${baseUrl}/api/video/render`, {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ provider: "kling", prompt: "Test clip" }),
    });
    assert.equal(klingRes.status, 503);
    const klingBody = await klingRes.json();
    assert.equal(klingBody.ok, false);
    assert.equal(klingBody.status, "unavailable");
    assert.ok(klingBody.setupGuide.includes("KLING_API_URL"));

    const runwayRes = await fetch(`${baseUrl}/api/video/render`, {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ provider: "runway", prompt: "Test clip" }),
    });
    assert.equal(runwayRes.status, 503);

    const lyriaRes = await fetch(`${baseUrl}/api/music/render`, {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ prompt: "Hausa Afrobeats" }),
    });
    assert.equal(lyriaRes.status, 503);
    const lyriaBody = await lyriaRes.json();
    assert.ok(lyriaBody.setupGuide.includes("LYRIA_API_URL"));
  } finally {
    if (prevKling !== undefined) process.env.KLING_API_URL = prevKling;
    if (prevRunway !== undefined) process.env.RUNWAY_API_URL = prevRunway;
    if (prevLyria !== undefined) process.env.LYRIA_API_URL = prevLyria;
  }
});

test("Built SPA serves index.html with FREE HAUSA AI CHAT VIDEO GENERATOR title", async () => {
  const res = await fetch(`${baseUrl}/`);
  assert.equal(res.status, 200);
  const html = await res.text();
  assert.ok(html.includes("<title>FREE HAUSA AI CHAT VIDEO GENERATOR</title>"));
  assert.ok(html.includes("/assets/neon-logo.jpg"));
});
