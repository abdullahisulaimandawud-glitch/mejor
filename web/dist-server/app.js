import express from "express";
import cors from "cors";
import path from "node:path";
import fs from "node:fs";
import { fileURLToPath } from "node:url";
import { buildProviderStatuses, dispatchExternalProvider, getChatModelName, getGeminiClient, getImageModelName, renderWithGeminiVeo, SONG_SCHEMA, STORYBOARD_SCHEMA, SYSTEM_HAUSA_PROMPT, VIDEO_EDIT_SCHEMA, } from "./providers.js";
const __filename = fileURLToPath(import.meta.url);
const __dirname = path.dirname(__filename);
export function createApp() {
    const app = express();
    app.use(cors());
    app.use(express.json({ limit: "25mb" }));
    // Health Check (Cloud Run readiness)
    app.get("/api/health", (_req, res) => {
        res.json({
            ok: true,
            service: "free-hausa-ai-chat-video-generator",
            timestamp: new Date().toISOString(),
        });
    });
    // Public Firebase Web Config (never contains secret AI keys)
    app.get("/api/public-config", (_req, res) => {
        const apiKey = process.env.FIREBASE_WEB_API_KEY?.trim() || "";
        const projectId = process.env.FIREBASE_WEB_PROJECT_ID?.trim() || "gen-lang-client-0372484207";
        const authDomain = process.env.FIREBASE_WEB_AUTH_DOMAIN?.trim() || `${projectId}.firebaseapp.com`;
        const appId = process.env.FIREBASE_WEB_APP_ID?.trim() || "";
        const databaseId = process.env.FIREBASE_DATABASE_ID?.trim() ||
            "ai-studio-android-hausaaiv-fdb1432b-35ed-40e6-9231-477dfbad6069";
        res.json({
            firebaseEnabled: Boolean(apiKey && appId),
            firebaseConfig: apiKey && appId ? { apiKey, authDomain, projectId, appId } : null,
            databaseId,
        });
    });
    // Live Provider Connection Matrix
    app.get("/api/providers/status", (_req, res) => {
        res.json({ providers: buildProviderStatuses() });
    });
    // 1. AI Chat Streaming (All Gemini Capabilities: Thinking, Search, URL Context, Code Execution, PDF Drafting, Vision & Multimodal Files)
    app.post("/api/chat/stream", async (req, res) => {
        const ai = getGeminiClient();
        if (!ai) {
            res.status(503).json({
                error: "GEMINI_API_KEY is not configured on the server. Add GEMINI_API_KEY in Cloud Run or web/.env.",
            });
            return;
        }
        const { history = [], message = "", languageMode = "BILINGUAL", capability = "FAST_CHAT", imageBase64, imageMimeType = "image/jpeg", attachmentBase64, attachmentMimeType, } = req.body;
        const cleanMessage = String(message || "").trim();
        if (!cleanMessage && !imageBase64 && !attachmentBase64) {
            res.status(400).json({ error: "Message text or media/file attachment is required." });
            return;
        }
        const langGuide = languageMode === "HAUSA"
            ? "Respond in fluent, natural Nigerian Hausa."
            : languageMode === "ENGLISH"
                ? "Respond in clear, natural English."
                : "Respond matching the user's language (Hausa, Nigerian Pidgin, or English) with bilingual clarity where helpful.";
        const modeGuide = capability === "GENERATE_PDF"
            ? "Format the output as a structured, publication-ready document suitable for PDF export: place a concise Title on line 1, followed by clean sections and headings."
            : capability === "DEEP_THINKING"
                ? "Think step-by-step and give a thorough, deeply reasoned response."
                : capability === "WEB_SEARCH"
                    ? "Use Google Search grounding for current, verified information."
                    : capability === "URL_CONTEXT"
                        ? "Read and synthesize any pasted webpage URLs carefully."
                        : capability === "CODE_EXECUTION"
                            ? "Use Python code execution whenever calculation, data analysis, or verification helps."
                            : "";
        const userParts = [];
        if (imageBase64) {
            userParts.push({ inlineData: { data: imageBase64, mimeType: imageMimeType } });
        }
        if (attachmentBase64 && attachmentMimeType) {
            userParts.push({ inlineData: { data: attachmentBase64, mimeType: attachmentMimeType } });
        }
        const directive = [langGuide, modeGuide].filter(Boolean).join(" ");
        userParts.push({
            text: `[${directive}]\n${cleanMessage || "Analyze the attached media/document in Hausa and English."}`,
        });
        const contents = [
            ...history.slice(-14).map((h) => ({
                role: h.role === "MODEL" ? "model" : "user",
                parts: [{ text: h.text }],
            })),
            {
                role: "user",
                parts: userParts,
            },
        ];
        const config = {
            systemInstruction: SYSTEM_HAUSA_PROMPT,
        };
        if (capability === "WEB_SEARCH") {
            config.tools = [{ googleSearch: {} }];
        }
        else if (capability === "URL_CONTEXT") {
            config.tools = [{ urlContext: {} }];
        }
        else if (capability === "CODE_EXECUTION") {
            config.tools = [{ codeExecution: {} }];
        }
        else if (capability === "DEEP_THINKING") {
            config.thinkingConfig = { thinkingBudget: 8192, includeThoughts: true };
        }
        res.setHeader("Content-Type", "text/event-stream; charset=utf-8");
        res.setHeader("Cache-Control", "no-cache");
        res.setHeader("Connection", "keep-alive");
        try {
            const stream = await ai.models.generateContentStream({
                model: getChatModelName(),
                contents: contents,
                config: config,
            });
            for await (const chunk of stream) {
                const candidate = chunk.candidates?.[0];
                const parts = candidate?.content?.parts || [];
                let deltaText = "";
                let thoughtDelta = "";
                if (parts.length > 0) {
                    for (const part of parts) {
                        if (part.thought && part.text) {
                            thoughtDelta += part.text;
                        }
                        else if (part.text) {
                            deltaText += part.text;
                        }
                        else if (part.executableCode?.code) {
                            const lang = String(part.executableCode.language || "PYTHON").toUpperCase();
                            deltaText += `\n\n[${lang} CODE]\n${part.executableCode.code}\n`;
                        }
                        else if (part.codeExecutionResult?.output) {
                            const outcome = String(part.codeExecutionResult.outcome || "OK");
                            deltaText += `\n[EXECUTION RESULT (${outcome})]\n${part.codeExecutionResult.output}\n`;
                        }
                    }
                }
                else if (chunk.text) {
                    deltaText = chunk.text;
                }
                if (thoughtDelta) {
                    res.write(`data: ${JSON.stringify({ thoughtDelta })}\n\n`);
                }
                if (deltaText) {
                    res.write(`data: ${JSON.stringify({ delta: deltaText })}\n\n`);
                }
                const groundingChunks = candidate?.groundingMetadata?.groundingChunks || [];
                const sources = groundingChunks
                    .map((c) => c.web)
                    .filter((w) => Boolean(w?.uri))
                    .map((w) => ({
                    uri: String(w.uri),
                    title: String(w.title || w.domain || w.uri),
                    domain: w.domain ? String(w.domain) : undefined,
                }));
                if (sources.length > 0) {
                    res.write(`data: ${JSON.stringify({ sources })}\n\n`);
                }
            }
            res.write(`data: ${JSON.stringify({ done: true })}\n\n`);
            res.end();
        }
        catch (err) {
            const msg = err instanceof Error ? err.message : "Chat streaming failed.";
            res.write(`data: ${JSON.stringify({ error: msg })}\n\n`);
            res.end();
        }
    });
    // 2. AI Image Generation (Nano Banana / Gemini Image)
    app.post("/api/image/generate", async (req, res) => {
        const ai = getGeminiClient();
        if (!ai) {
            res.status(503).json({
                error: "GEMINI_API_KEY is not configured on the server. Add GEMINI_API_KEY to enable image generation.",
            });
            return;
        }
        const { prompt = "", stylePreset = "", aspectRatio = "1:1", usePro = false, referenceImageBase64, referenceMimeType = "image/png", } = req.body;
        if (!String(prompt).trim()) {
            res.status(400).json({ error: "Please provide an image prompt." });
            return;
        }
        const fullPrompt = [
            String(prompt).trim(),
            stylePreset ? `Style direction: ${stylePreset}.` : "",
            referenceImageBase64
                ? "Maintain strict character facial consistency and identity from the attached reference photo."
                : "",
            `Target aspect ratio: ${aspectRatio}.`,
        ]
            .filter(Boolean)
            .join(" ");
        try {
            const modelName = getImageModelName(Boolean(usePro));
            const parts = [];
            if (referenceImageBase64) {
                parts.push({ inlineData: { data: referenceImageBase64, mimeType: referenceMimeType } });
            }
            parts.push({ text: fullPrompt });
            const response = await ai.models.generateContent({
                model: modelName,
                contents: [{ role: "user", parts }],
                config: {
                    responseModalities: ["IMAGE", "TEXT"],
                },
            });
            const candidateParts = response.candidates?.[0]?.content?.parts || [];
            const imgPart = candidateParts.find((p) => p.inlineData?.data);
            if (!imgPart?.inlineData?.data) {
                res.status(502).json({
                    error: response.text ||
                        "Image model did not return image bytes. Verify that your GEMINI_API_KEY supports Gemini image generation.",
                });
                return;
            }
            res.json({
                imageBase64: imgPart.inlineData.data,
                mimeType: imgPart.inlineData.mimeType || "image/png",
                model: modelName,
                promptUsed: fullPrompt,
            });
        }
        catch (err) {
            const msg = err instanceof Error ? err.message : "Image generation failed.";
            res.status(500).json({ error: msg });
        }
    });
    // 3. AI Photo Editor (Identity-Preserving Multimodal Edits)
    app.post("/api/photo/edit", async (req, res) => {
        const ai = getGeminiClient();
        if (!ai) {
            res.status(503).json({
                error: "GEMINI_API_KEY is not configured on the server.",
            });
            return;
        }
        const { imageBase64, mimeType = "image/png", instruction = "", } = req.body;
        if (!imageBase64 || !String(instruction).trim()) {
            res.status(400).json({ error: "Both an uploaded photo and an edit instruction are required." });
            return;
        }
        try {
            const modelName = getImageModelName(false);
            const response = await ai.models.generateContent({
                model: modelName,
                contents: [
                    {
                        role: "user",
                        parts: [
                            { inlineData: { data: imageBase64, mimeType } },
                            { text: instruction },
                        ],
                    },
                ],
                config: {
                    responseModalities: ["IMAGE", "TEXT"],
                },
            });
            const candidateParts = response.candidates?.[0]?.content?.parts || [];
            const imgPart = candidateParts.find((p) => p.inlineData?.data);
            if (!imgPart?.inlineData?.data) {
                res.status(502).json({
                    error: response.text || "Photo editor did not return an edited image.",
                });
                return;
            }
            res.json({
                imageBase64: imgPart.inlineData.data,
                mimeType: imgPart.inlineData.mimeType || "image/png",
                model: modelName,
            });
        }
        catch (err) {
            const msg = err instanceof Error ? err.message : "Photo edit failed.";
            res.status(500).json({ error: msg });
        }
    });
    // 4. Video Studio: Structured AI Director Storyboard
    app.post("/api/video/storyboard", async (req, res) => {
        const ai = getGeminiClient();
        if (!ai) {
            res.status(503).json({ error: "GEMINI_API_KEY is not configured on the server." });
            return;
        }
        const { prompt = "", mode = "Text-to-Video", aspectRatio = "9:16", environmentStyle = "Kano Palace & Heritage", dialogueLanguage = "Hausa + English", } = req.body;
        if (!String(prompt).trim()) {
            res.status(400).json({ error: "Please enter a video concept prompt." });
            return;
        }
        try {
            const response = await ai.models.generateContent({
                model: getChatModelName(),
                contents: `Create a professional AI video production storyboard plan.
Mode: ${mode}
Aspect Ratio: ${aspectRatio}
Environment & Culture: ${environmentStyle}
Dialogue Language: ${dialogueLanguage}
Concept: ${prompt}
Generate 3 realistic, deeply detailed scenes with consistent human character descriptions, natural facial expressions, authentic African/Hausa setting details, cinematic camera direction, and synchronized dialogue/audio cues.`,
                config: {
                    responseMimeType: "application/json",
                    responseSchema: STORYBOARD_SCHEMA,
                },
            });
            const parsed = JSON.parse(response.text || "{}");
            res.json({
                ...parsed,
                aspectRatio,
                providerPayloadJson: JSON.stringify(parsed, null, 2),
            });
        }
        catch (err) {
            const msg = err instanceof Error ? err.message : "Storyboard generation failed.";
            res.status(500).json({ error: msg });
        }
    });
    // 5. Video Studio: Real Veo / Kling / Runway Adapter Dispatch
    app.post("/api/video/render", async (req, res) => {
        const { provider = "veo", prompt = "", aspectRatio = "16:9", mode = "Text-to-Video", imageBase64, imageMimeType, } = req.body;
        if (!String(prompt).trim()) {
            res.status(400).json({ error: "Please provide a video prompt." });
            return;
        }
        if (provider === "kling") {
            const result = await dispatchExternalProvider("Kling AI", process.env.KLING_API_URL, process.env.KLING_API_KEY, { provider: "kling", prompt, aspectRatio, mode }, "Set KLING_API_URL and KLING_API_KEY in Cloud Run environment variables to enable Kling AI video rendering.");
            res.status(result.ok ? 200 : result.status === "unavailable" ? 503 : 502).json(result);
            return;
        }
        if (provider === "runway") {
            const result = await dispatchExternalProvider("Runway Gen-4", process.env.RUNWAY_API_URL, process.env.RUNWAY_API_KEY, { provider: "runway", prompt, aspectRatio, mode }, "Set RUNWAY_API_URL and RUNWAY_API_KEY in Cloud Run environment variables to enable Runway Gen-4 rendering.");
            res.status(result.ok ? 200 : result.status === "unavailable" ? 503 : 502).json(result);
            return;
        }
        // Default: Google Veo (custom proxy if VEO_API_URL set, else direct @google/genai Veo)
        if (process.env.VEO_API_URL?.trim()) {
            const result = await dispatchExternalProvider("Google Veo", process.env.VEO_API_URL, process.env.VEO_API_KEY, { provider: "veo", prompt, aspectRatio, mode }, "Check VEO_API_URL configuration.");
            res.status(result.ok ? 200 : 502).json(result);
            return;
        }
        const veoResult = await renderWithGeminiVeo(prompt, aspectRatio, imageBase64, imageMimeType);
        res.status(veoResult.ok ? 200 : veoResult.status === "unavailable" ? 503 : 502).json(veoResult);
    });
    // 6. Music Studio: Suno-Style Hausa / Afrobeats Songwriter (Simple + Custom Mode)
    app.post("/api/music/compose", async (req, res) => {
        const ai = getGeminiClient();
        if (!ai) {
            res.status(503).json({ error: "GEMINI_API_KEY is not configured on the server." });
            return;
        }
        const { prompt = "", genre = "Traditional Hausa", mood = "Uplifting", language = "Hausa", instrumentalOnly = false, customTitle = "", customLyrics = "", styleTags = "", } = req.body;
        const effectivePrompt = [customTitle, styleTags, prompt, customLyrics.slice(0, 240)]
            .filter((v) => String(v || "").trim().length > 0)
            .join(" • ");
        if (!effectivePrompt.trim()) {
            res.status(400).json({ error: "Please enter a song prompt, title, style tags, or custom lyrics." });
            return;
        }
        const effectiveStyle = String(styleTags || "").trim() || `${genre}, ${mood}`;
        try {
            const promptBody = [
                "Compose a complete Suno-grade studio music arrangement.",
                `Genre & Style Tags: ${effectiveStyle}`,
                `Mood: ${mood}`,
                `Language: ${language}`,
                `Instrumental Only: ${Boolean(instrumentalOnly)}`,
                customTitle.trim() ? `Use Song Title: ${customTitle.trim()}` : "",
                customLyrics.trim() && !instrumentalOnly
                    ? `Preserve and musically arrange these user-written lyrics with [Verse]/[Chorus] cues:\n${customLyrics.trim()}`
                    : instrumentalOnly
                        ? "Provide structured instrumental section cues ([Intro Groove], [Kalangu Solo], [Main Drop], [Outro]) in the lyrics field instead of sung lyrics."
                        : `Write authentic, catchy, rhythmic song lyrics with [Intro], [Verse 1], [Chorus], [Verse 2], [Bridge], [Outro] tags in ${language}.`,
                `Theme/Prompt: ${effectivePrompt}`,
                'Provide a realistic 4-chord progression array like ["Am", "F", "C", "G"] matching the musicalKey.',
            ]
                .filter(Boolean)
                .join("\n");
            const response = await ai.models.generateContent({
                model: getChatModelName(),
                contents: promptBody,
                config: {
                    responseMimeType: "application/json",
                    responseSchema: SONG_SCHEMA,
                },
            });
            const parsed = JSON.parse(response.text || "{}");
            const chords = Array.isArray(parsed.chordProgression) && parsed.chordProgression.length > 0
                ? parsed.chordProgression
                : ["Am", "F", "C", "G"];
            const bpmNum = Math.min(150, Math.max(72, Number(parsed.bpm) || 104));
            res.json({
                ...parsed,
                title: customTitle.trim() || String(parsed.title || "Hausa Studio Track"),
                genre,
                mood,
                bpm: bpmNum,
                styleTags: String(parsed.styleTags || effectiveStyle),
                chordProgression: chords,
                vocalStyle: String(parsed.vocalStyle || (instrumentalOnly ? "Instrumental" : "Expressive Lead Vocal")),
                lyrics: customLyrics.trim() && !instrumentalOnly
                    ? customLyrics.trim()
                    : String(parsed.lyrics || ""),
                durationSec: 36,
            });
        }
        catch (err) {
            const msg = err instanceof Error ? err.message : "Song composition failed.";
            res.status(500).json({ error: msg });
        }
    });
    // 6b. Music Studio: AI Lyrics Writer for Custom Mode
    app.post("/api/music/lyrics", async (req, res) => {
        const ai = getGeminiClient();
        if (!ai) {
            res.status(503).json({ error: "GEMINI_API_KEY is not configured on the server." });
            return;
        }
        const { topic = "", styleTags = "Traditional Hausa, Afrobeats", language = "Hausa", } = req.body;
        if (!String(topic).trim()) {
            res.status(400).json({ error: "Please enter a song topic or title to generate lyrics." });
            return;
        }
        try {
            const response = await ai.models.generateContent({
                model: getChatModelName(),
                contents: `Write catchy, rhythmic song lyrics formatted for an AI music studio.
Include clear section tags: [Intro], [Verse 1], [Chorus], [Verse 2], [Bridge], [Outro].
Style/Genre: ${styleTags}
Language: ${language}
Topic/Story: ${topic}
Return ONLY the formatted lyrics with section tags (no preamble).`,
            });
            res.json({ lyrics: (response.text || "").trim() });
        }
        catch (err) {
            const msg = err instanceof Error ? err.message : "Lyric drafting failed.";
            res.status(500).json({ error: msg });
        }
    });
    // 7. Music Studio: Lyria Audio Render Adapter
    app.post("/api/music/render", async (req, res) => {
        const { prompt = "", genre = "Afrobeats", mood = "Uplifting", instrumentalOnly = false } = req.body;
        const result = await dispatchExternalProvider("Google Lyria", process.env.LYRIA_API_URL, process.env.LYRIA_API_KEY, { provider: "lyria", prompt, genre, mood, instrumentalOnly }, "Set LYRIA_API_URL and LYRIA_API_KEY in Cloud Run environment variables to synthesize WAV/MP3 audio via Google Lyria. Gemini Songwriter lyrics & arrangement remain live.");
        res.status(result.ok ? 200 : result.status === "unavailable" ? 503 : 502).json(result);
    });
    // 8. Video Editor: Bilingual Hausa/English Subtitles & Sound Cue Plan
    app.post("/api/video/edit-plan", async (req, res) => {
        const ai = getGeminiClient();
        if (!ai) {
            res.status(503).json({ error: "GEMINI_API_KEY is not configured on the server." });
            return;
        }
        const { videoDescription = "", targetMood = "Cinematic Kannywood Drama" } = req.body;
        if (!String(videoDescription).trim()) {
            res.status(400).json({ error: "Describe the video clip to generate bilingual subtitles and sound cues." });
            return;
        }
        try {
            const response = await ai.models.generateContent({
                model: getChatModelName(),
                contents: `Generate bilingual Hausa & English subtitle cues, sound design SFX/music cues, and cinematic color grading notes for this video clip:
Description: ${videoDescription}
Desired Aesthetic/Mood: ${targetMood}`,
                config: {
                    responseMimeType: "application/json",
                    responseSchema: VIDEO_EDIT_SCHEMA,
                },
            });
            res.json(JSON.parse(response.text || "{}"));
        }
        catch (err) {
            const msg = err instanceof Error ? err.message : "Failed to generate video edit plan.";
            res.status(500).json({ error: msg });
        }
    });
    // Static production frontend serving (when built into web/dist)
    const distDir = path.resolve(__dirname, "../dist");
    if (fs.existsSync(distDir)) {
        app.use(express.static(distDir));
        app.get("*", (req, res, next) => {
            if (req.path.startsWith("/api/")) {
                next();
                return;
            }
            res.sendFile(path.join(distDir, "index.html"));
        });
    }
    return app;
}
