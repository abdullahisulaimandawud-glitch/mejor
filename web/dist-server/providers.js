import { GoogleGenAI, Type } from "@google/genai";
export function getGeminiClient() {
    const apiKey = process.env.GEMINI_API_KEY?.trim();
    if (!apiKey)
        return null;
    return new GoogleGenAI({ apiKey });
}
export function getChatModelName() {
    return process.env.GEMINI_CHAT_MODEL?.trim() || "gemini-2.5-flash";
}
export function getImageModelName(pro) {
    if (pro) {
        return process.env.GEMINI_PRO_IMAGE_MODEL?.trim() || "gemini-2.5-flash-image";
    }
    return process.env.GEMINI_IMAGE_MODEL?.trim() || "gemini-2.5-flash-image";
}
export function buildProviderStatuses() {
    const hasGemini = Boolean(process.env.GEMINI_API_KEY?.trim());
    const hasVeoProxy = Boolean(process.env.VEO_API_URL?.trim());
    const hasKling = Boolean(process.env.KLING_API_URL?.trim());
    const hasRunway = Boolean(process.env.RUNWAY_API_URL?.trim());
    const hasLyria = Boolean(process.env.LYRIA_API_URL?.trim());
    return [
        {
            id: "gemini",
            name: "Gemini AI Chat & Director",
            capability: "Fluent Hausa/English Chat, Storyboards & Subtitles",
            status: hasGemini ? "CONNECTED" : "BACKEND_REQUIRED",
            detail: hasGemini
                ? `Live via server-side GEMINI_API_KEY (${getChatModelName()})`
                : "Set GEMINI_API_KEY in server environment variables to activate live Gemini AI.",
            setupRequirement: "Add GEMINI_API_KEY in Cloud Run environment variables or web/.env",
        },
        {
            id: "nano_banana",
            name: "Nano Banana Image Studio",
            capability: "AI Image Generation & Identity-Preserving Photo Editor",
            status: hasGemini ? "CONNECTED" : "BACKEND_REQUIRED",
            detail: hasGemini
                ? `Live via server-side Gemini Image API (${getImageModelName(false)})`
                : "Requires server-side GEMINI_API_KEY with image generation access.",
            setupRequirement: "Configure GEMINI_API_KEY on the server with billing enabled for image models.",
        },
        {
            id: "veo",
            name: "Google Veo",
            capability: "Text-to-Video & Image-to-Video + Synchronized Audio",
            status: hasVeoProxy || hasGemini ? "CONNECTED" : "BACKEND_REQUIRED",
            detail: hasVeoProxy
                ? "Connected to configured server-side VEO_API_URL proxy."
                : hasGemini
                    ? "Using server-side Gemini Veo API (requires Veo billing access on GEMINI_API_KEY)."
                    : "Requires GEMINI_API_KEY (with Veo enabled) or VEO_API_URL on the server.",
            setupRequirement: "Set GEMINI_API_KEY with Veo access or VEO_API_URL in Cloud Run env.",
        },
        {
            id: "kling",
            name: "Kling AI",
            capability: "Cinema Motion & Character Consistency Video",
            status: hasKling ? "CONNECTED" : "BACKEND_REQUIRED",
            detail: hasKling
                ? "Connected via server-side KLING_API_URL."
                : "Kling AI requires KLING_API_URL and KLING_API_KEY configured on the server.",
            setupRequirement: "Set KLING_API_URL and KLING_API_KEY in server environment variables.",
        },
        {
            id: "runway",
            name: "Runway Gen-4",
            capability: "Video-to-Video & Cinematic Effects",
            status: hasRunway ? "CONNECTED" : "BACKEND_REQUIRED",
            detail: hasRunway
                ? "Connected via server-side RUNWAY_API_URL."
                : "Runway Gen-4 requires RUNWAY_API_URL and RUNWAY_API_KEY configured on the server.",
            setupRequirement: "Set RUNWAY_API_URL and RUNWAY_API_KEY in server environment variables.",
        },
        {
            id: "lyria",
            name: "Google Lyria",
            capability: "Full-Track Afrobeats & Hausa Audio Synthesis",
            status: hasLyria ? "CONNECTED" : "BACKEND_REQUIRED",
            detail: hasLyria
                ? "Connected via server-side LYRIA_API_URL."
                : "Audio synthesis requires LYRIA_API_URL (Vertex AI Lyria proxy). Gemini Songwriter is live when GEMINI_API_KEY is set.",
            setupRequirement: "Set LYRIA_API_URL and LYRIA_API_KEY in Cloud Run env.",
        },
    ];
}
export const SYSTEM_HAUSA_PROMPT = `
You are the intelligent creative AI assistant inside FREE HAUSA AI CHAT VIDEO GENERATOR.
- You understand and speak fluent standard Hausa (including Nigerian Hausa expressions, proverbs/karin magana, respectful greetings like Sannu, Barka da zuwa, Ina kwana, and Kannywood film & music terminology), as well as English and Nigerian Pidgin.
- Match the user's selected language mode (Hausa, English, or Bilingual).
- Help creators write stories, scripts, video prompts, song lyrics, explain complex topics, and analyze uploaded images.
- Keep responses accurate, grounded, and culturally authentic.
`.trim();
export const STORYBOARD_SCHEMA = {
    type: Type.OBJECT,
    properties: {
        title: { type: Type.STRING },
        logline: { type: Type.STRING },
        characterBible: { type: Type.STRING },
        scenes: {
            type: Type.ARRAY,
            items: {
                type: Type.OBJECT,
                properties: {
                    sceneNumber: { type: Type.INTEGER },
                    visualPrompt: { type: Type.STRING },
                    cameraMovement: { type: Type.STRING },
                    lighting: { type: Type.STRING },
                    hausaDialogue: { type: Type.STRING },
                    audioCues: { type: Type.STRING },
                    durationSec: { type: Type.INTEGER },
                },
                required: [
                    "sceneNumber",
                    "visualPrompt",
                    "cameraMovement",
                    "lighting",
                    "hausaDialogue",
                    "audioCues",
                    "durationSec",
                ],
            },
        },
    },
    required: ["title", "logline", "characterBible", "scenes"],
};
export const SONG_SCHEMA = {
    type: Type.OBJECT,
    properties: {
        title: { type: Type.STRING },
        bpm: { type: Type.INTEGER },
        musicalKey: { type: Type.STRING },
        styleTags: { type: Type.STRING },
        vocalStyle: { type: Type.STRING },
        chordProgression: { type: Type.ARRAY, items: { type: Type.STRING } },
        instruments: { type: Type.ARRAY, items: { type: Type.STRING } },
        lyrics: { type: Type.STRING },
        productionNotes: { type: Type.STRING },
    },
    required: [
        "title",
        "bpm",
        "musicalKey",
        "styleTags",
        "vocalStyle",
        "chordProgression",
        "instruments",
        "lyrics",
        "productionNotes",
    ],
};
export const VIDEO_EDIT_SCHEMA = {
    type: Type.OBJECT,
    properties: {
        summary: { type: Type.STRING },
        subtitles: {
            type: Type.ARRAY,
            items: {
                type: Type.OBJECT,
                properties: {
                    timecode: { type: Type.STRING },
                    hausaText: { type: Type.STRING },
                    englishText: { type: Type.STRING },
                },
                required: ["timecode", "hausaText", "englishText"],
            },
        },
        soundDesignCues: { type: Type.ARRAY, items: { type: Type.STRING } },
        colorGradeNotes: { type: Type.STRING },
    },
    required: ["summary", "subtitles", "soundDesignCues", "colorGradeNotes"],
};
export async function dispatchExternalProvider(providerName, urlEnv, keyEnv, payload, setupGuide) {
    const endpoint = urlEnv?.trim();
    if (!endpoint) {
        return {
            ok: false,
            providerName,
            status: "unavailable",
            reason: `${providerName} server endpoint is not configured.`,
            setupGuide,
        };
    }
    try {
        const headers = {
            "Content-Type": "application/json",
        };
        if (keyEnv?.trim()) {
            headers["Authorization"] = `Bearer ${keyEnv.trim()}`;
        }
        const res = await fetch(endpoint, {
            method: "POST",
            headers,
            body: JSON.stringify(payload),
        });
        const text = await res.text();
        let parsed = null;
        try {
            parsed = JSON.parse(text);
        }
        catch {
            parsed = null;
        }
        if (!res.ok) {
            return {
                ok: false,
                providerName,
                status: "failed",
                reason: `HTTP ${res.status}: ${parsed?.error || text.slice(0, 240) || res.statusText}`,
            };
        }
        const mediaUrl = String(parsed?.mediaUrl || parsed?.videoUrl || parsed?.audioUrl || "");
        const jobId = String(parsed?.jobId || `job_${Date.now()}`);
        if (!mediaUrl) {
            return {
                ok: false,
                providerName,
                status: "failed",
                reason: `${providerName} returned HTTP ${res.status} without a mediaUrl/videoUrl/audioUrl.`,
            };
        }
        return {
            ok: true,
            providerName,
            status: "success",
            mediaUrl,
            jobId,
        };
    }
    catch (err) {
        return {
            ok: false,
            providerName,
            status: "failed",
            reason: err instanceof Error ? err.message : `Failed to contact ${providerName} endpoint.`,
        };
    }
}
export async function renderWithGeminiVeo(prompt, aspectRatio, imageBase64, imageMimeType) {
    const ai = getGeminiClient();
    if (!ai) {
        return {
            ok: false,
            providerName: "Google Veo",
            status: "unavailable",
            reason: "GEMINI_API_KEY is not configured on the server.",
            setupGuide: "Set GEMINI_API_KEY (with Veo access) or VEO_API_URL in server environment variables.",
        };
    }
    const veoModel = process.env.VEO_MODEL?.trim() || "veo-2.0-generate-001";
    try {
        const cleanAspect = aspectRatio === "16:9" || aspectRatio === "9:16" ? aspectRatio : "16:9";
        let operation = await ai.models.generateVideos({
            model: veoModel,
            prompt,
            ...(imageBase64
                ? {
                    image: {
                        imageBytes: imageBase64,
                        mimeType: imageMimeType || "image/png",
                    },
                }
                : {}),
            config: {
                aspectRatio: cleanAspect,
                numberOfVideos: 1,
            },
        });
        // Poll up to ~45 seconds for short cloud render response
        const maxPolls = 9;
        let polls = 0;
        while (!operation.done && polls < maxPolls) {
            await new Promise((r) => setTimeout(r, 5000));
            operation = await ai.operations.getVideosOperation({ operation });
            polls++;
        }
        if (!operation.done) {
            return {
                ok: false,
                providerName: "Google Veo",
                status: "failed",
                reason: "Veo video render is still processing on Google servers (exceeded 45s request window). Try a shorter prompt or check your Veo quota/proxy.",
            };
        }
        const generated = operation.response?.generatedVideos?.[0];
        const videoUri = generated?.video?.uri;
        const videoBytes = generated?.video?.videoBytes;
        if (videoBytes) {
            return {
                ok: true,
                providerName: "Google Veo",
                status: "success",
                mediaUrl: `data:video/mp4;base64,${videoBytes}`,
                mimeType: "video/mp4",
                jobId: operation.name || `veo_${Date.now()}`,
            };
        }
        if (videoUri) {
            // Proxy download server-side so GEMINI_API_KEY stays off the client
            const dlUrl = videoUri.includes("?")
                ? `${videoUri}&key=${encodeURIComponent(process.env.GEMINI_API_KEY || "")}`
                : `${videoUri}?key=${encodeURIComponent(process.env.GEMINI_API_KEY || "")}`;
            const videoRes = await fetch(dlUrl);
            if (videoRes.ok) {
                const arrBuf = await videoRes.arrayBuffer();
                const b64 = Buffer.from(arrBuf).toString("base64");
                return {
                    ok: true,
                    providerName: "Google Veo",
                    status: "success",
                    mediaUrl: `data:video/mp4;base64,${b64}`,
                    mimeType: "video/mp4",
                    jobId: operation.name || `veo_${Date.now()}`,
                };
            }
        }
        return {
            ok: false,
            providerName: "Google Veo",
            status: "failed",
            reason: "Veo completed without returning downloadable video bytes.",
        };
    }
    catch (err) {
        const message = err instanceof Error ? err.message : "Veo video generation failed.";
        return {
            ok: false,
            providerName: "Google Veo",
            status: "failed",
            reason: message,
        };
    }
}
