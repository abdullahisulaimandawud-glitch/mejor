export interface EncodedImage {
  base64: string;
  mimeType: string;
  dataUrl: string;
  fileName: string;
}

/**
 * Resizes an uploaded browser image file (max 1280px) and returns clean JPEG/PNG base64 + dataUrl.
 */
export async function fileToResizedBase64(file: File, maxDimension = 1280): Promise<EncodedImage> {
  const dataUrl = await new Promise<string>((resolve, reject) => {
    const reader = new FileReader();
    reader.onload = () => resolve(String(reader.result || ""));
    reader.onerror = () => reject(new Error("Could not read selected image file."));
    reader.readAsDataURL(file);
  });

  const img = await new Promise<HTMLImageElement>((resolve, reject) => {
    const el = new Image();
    el.onload = () => resolve(el);
    el.onerror = () => reject(new Error("Unsupported or corrupted image file."));
    el.src = dataUrl;
  });

  let { width, height } = img;
  if (width > maxDimension || height > maxDimension) {
    const ratio = Math.min(maxDimension / width, maxDimension / height);
    width = Math.max(1, Math.round(width * ratio));
    height = Math.max(1, Math.round(height * ratio));
  }

  const canvas = document.createElement("canvas");
  canvas.width = width;
  canvas.height = height;
  const ctx = canvas.getContext("2d");
  if (!ctx) {
    const rawBase64 = dataUrl.split(",")[1] || "";
    return {
      base64: rawBase64,
      mimeType: file.type || "image/jpeg",
      dataUrl,
      fileName: file.name,
    };
  }

  ctx.drawImage(img, 0, 0, width, height);
  const outMime = file.type === "image/png" ? "image/png" : "image/jpeg";
  const outDataUrl = canvas.toDataURL(outMime, 0.9);
  const base64 = outDataUrl.split(",")[1] || "";
  return {
    base64,
    mimeType: outMime,
    dataUrl: outDataUrl,
    fileName: file.name,
  };
}

export function downloadBlobFile(blob: Blob, fileName: string): number {
  const url = URL.createObjectURL(blob);
  const a = document.createElement("a");
  a.href = url;
  a.download = fileName;
  document.body.appendChild(a);
  a.click();
  document.body.removeChild(a);
  setTimeout(() => URL.revokeObjectURL(url), 1500);
  return blob.size;
}

export function downloadBase64Media(base64: string, mimeType: string, fileName: string): number {
  const byteString = atob(base64);
  const bytes = new Uint8Array(byteString.length);
  for (let i = 0; i < byteString.length; i++) {
    bytes[i] = byteString.charCodeAt(i);
  }
  const blob = new Blob([bytes], { type: mimeType });
  return downloadBlobFile(blob, fileName);
}

export function downloadTextFile(text: string, fileName: string, mimeType = "text/plain;charset=utf-8"): number {
  const blob = new Blob([text], { type: mimeType });
  return downloadBlobFile(blob, fileName);
}

export async function downloadRemoteMediaUrl(mediaUrl: string, fileName: string): Promise<number> {
  if (mediaUrl.startsWith("data:")) {
    const [meta, b64] = mediaUrl.split(",");
    const mimeMatch = meta.match(/^data:([^;]+)/);
    return downloadBase64Media(b64 || "", mimeMatch?.[1] || "video/mp4", fileName);
  }
  const res = await fetch(mediaUrl);
  if (!res.ok) {
    throw new Error(`Download failed (${res.status}).`);
  }
  const blob = await res.blob();
  return downloadBlobFile(blob, fileName);
}

export async function shareOrCopyText(title: string, text: string): Promise<"shared" | "copied"> {
  if (typeof navigator !== "undefined" && navigator.share) {
    try {
      await navigator.share({ title, text });
      return "shared";
    } catch {
      // User dismissed or unsupported; fall back to clipboard
    }
  }
  if (typeof navigator !== "undefined" && navigator.clipboard) {
    await navigator.clipboard.writeText(`${title}\n\n${text}`);
    return "copied";
  }
  throw new Error("Sharing and clipboard access are unavailable in this browser.");
}

export interface EncodedAttachment {
  base64: string;
  mimeType: string;
  fileName: string;
  sizeBytes: number;
}

export async function fileToAttachmentBase64(
  file: File,
  maxBytes = 15 * 1024 * 1024
): Promise<EncodedAttachment> {
  if (file.size > maxBytes) {
    throw new Error("File exceeds the 15 MB limit for Gemini analysis.");
  }
  const dataUrl = await new Promise<string>((resolve, reject) => {
    const reader = new FileReader();
    reader.onload = () => resolve(String(reader.result || ""));
    reader.onerror = () => reject(new Error("Failed to read selected file."));
    reader.readAsDataURL(file);
  });
  const base64 = dataUrl.split(",")[1] || "";
  return {
    base64,
    mimeType: file.type || "application/octet-stream",
    fileName: file.name,
    sizeBytes: file.size,
  };
}

function sanitizePdfText(input: string): string {
  // Map Hausa hooked letters & smart quotes safely into Helvetica WinAnsi ASCII
  return input
    .replace(/ɓ/g, "b")
    .replace(/Ɓ/g, "B")
    .replace(/ɗ/g, "d")
    .replace(/Ɗ/g, "D")
    .replace(/ƙ/g, "k")
    .replace(/Ƙ/g, "K")
    .replace(/ƴ/g, "y")
    .replace(/Ƴ/g, "Y")
    .replace(/[‘’]/g, "'")
    .replace(/[“”]/g, '"')
    .replace(/[–—]/g, "-")
    .replace(/[^\x20-\x7E]/g, " ");
}

function escapePdfLiteral(text: string): string {
  return sanitizePdfText(text)
    .replace(/\\/g, "\\\\")
    .replace(/\(/g, "\\(")
    .replace(/\)/g, "\\)");
}

function wrapPdfLines(text: string, maxChars = 84): string[] {
  const out: string[] = [];
  const paragraphs = text.replace(/\r\n/g, "\n").split("\n");
  for (const para of paragraphs) {
    const trimmed = para.trimEnd();
    if (!trimmed) {
      out.push("");
      continue;
    }
    const words = trimmed.split(/\s+/);
    let current = "";
    for (const word of words) {
      if (!current) {
        current = word;
      } else if (current.length + 1 + word.length <= maxChars) {
        current += ` ${word}`;
      } else {
        out.push(current);
        current = word;
      }
      while (current.length > maxChars) {
        out.push(current.slice(0, maxChars));
        current = current.slice(maxChars);
      }
    }
    if (current) out.push(current);
  }
  return out;
}

/**
 * Generates a standards-compliant multi-page PDF 1.4 Blob client-side with zero external dependencies.
 */
export function generatePdfBlob(title: string, bodyText: string): Blob {
  const cleanTitle = (title || "Hausa AI Document").trim().slice(0, 72);
  const lines = wrapPdfLines(bodyText || "(No content)", 84);
  const linesPerFirstPage = 41;
  const linesPerNextPage = 46;

  const pages: string[][] = [];
  if (lines.length === 0) {
    pages.push(["(Empty document)"]);
  } else {
    pages.push(lines.slice(0, linesPerFirstPage));
    let idx = linesPerFirstPage;
    while (idx < lines.length) {
      pages.push(lines.slice(idx, idx + linesPerNextPage));
      idx += linesPerNextPage;
    }
  }

  const totalPages = pages.length;
  const objects: string[] = [];
  // 1 = Catalog, 2 = Pages, 3 = Regular Font, 4 = Bold Font
  objects.push("1 0 obj\n<< /Type /Catalog /Pages 2 0 R >>\nendobj\n");
  const pageObjNumbers: number[] = [];
  const baseObjNum = 5;
  for (let p = 0; p < totalPages; p++) {
    pageObjNumbers.push(baseObjNum + p * 2);
  }
  objects.push(
    `2 0 obj\n<< /Type /Pages /Kids [${pageObjNumbers.map((n) => `${n} 0 R`).join(" ")}] /Count ${totalPages} >>\nendobj\n`
  );
  objects.push("3 0 obj\n<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica >>\nendobj\n");
  objects.push("4 0 obj\n<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica-Bold >>\nendobj\n");

  const timestamp = new Date().toLocaleString();
  for (let p = 0; p < totalPages; p++) {
    const pageObjNum = baseObjNum + p * 2;
    const contentObjNum = pageObjNum + 1;
    const ops: string[] = [];

    if (p === 0) {
      ops.push("0.07 0.09 0.19 rg 0 746 595 96 re f");
      ops.push("0.58 0.33 1.00 rg 0 742 595 4 re f");
      ops.push("BT /F2 9 Tf 0.22 0.74 0.97 rg 44 812 Td (FREE HAUSA AI CHAT VIDEO GENERATOR - GEMINI PDF) Tj ET");
      ops.push(`BT /F2 15 Tf 1 1 1 rg 44 786 Td (${escapePdfLiteral(cleanTitle)}) Tj ET`);
      ops.push(`BT /F1 9 Tf 0.75 0.80 0.92 rg 44 764 Td (Generated on ${escapePdfLiteral(timestamp)}) Tj ET`);
    } else {
      ops.push(`BT /F2 9 Tf 0.45 0.50 0.62 rg 44 806 Td (FREE HAUSA AI - ${escapePdfLiteral(cleanTitle.slice(0, 48))}) Tj ET`);
      ops.push("0.58 0.33 1.00 rg 44 798 507 1.5 re f");
    }

    let y = p === 0 ? 714 : 772;
    for (const line of pages[p]) {
      if (line.length > 0) {
        ops.push(`BT /F1 11 Tf 0.10 0.12 0.19 rg 44 ${y} Td (${escapePdfLiteral(line)}) Tj ET`);
      }
      y -= 16;
    }

    ops.push(`BT /F1 9 Tf 0.45 0.50 0.62 rg 44 28 Td (Page ${p + 1} of ${totalPages} - Hausa AI Studio) Tj ET`);

    const streamBody = ops.join("\n");
    objects.push(
      `${pageObjNum} 0 obj\n<< /Type /Page /Parent 2 0 R /MediaBox [0 0 595 842] /Resources << /Font << /F1 3 0 R /F2 4 0 R >> >> /Contents ${contentObjNum} 0 R >>\nendobj\n`
    );
    objects.push(
      `${contentObjNum} 0 obj\n<< /Length ${streamBody.length} >>\nstream\n${streamBody}\nendstream\nendobj\n`
    );
  }

  let pdf = "%PDF-1.4\n";
  const offsets: number[] = [0];
  for (const obj of objects) {
    offsets.push(pdf.length);
    pdf += obj;
  }
  const xrefStart = pdf.length;
  pdf += `xref\n0 ${objects.length + 1}\n0000000000 65535 f \n`;
  for (let i = 1; i <= objects.length; i++) {
    pdf += `${String(offsets[i]).padStart(10, "0")} 00000 n \n`;
  }
  pdf += `trailer\n<< /Size ${objects.length + 1} /Root 1 0 R >>\nstartxref\n${xrefStart}\n%%EOF`;

  return new Blob([pdf], { type: "application/pdf" });
}

export function downloadPdfDocument(title: string, bodyText: string, fileName: string): number {
  const safeName = fileName.endsWith(".pdf") ? fileName : `${fileName}.pdf`;
  const blob = generatePdfBlob(title, bodyText);
  return downloadBlobFile(blob, safeName);
}

export function formatBytes(bytes: number): string {
  if (!bytes || bytes <= 0) return "0 B";
  if (bytes < 1024) return `${bytes} B`;
  if (bytes < 1024 * 1024) return `${(bytes / 1024).toFixed(1)} KB`;
  return `${(bytes / (1024 * 1024)).toFixed(2)} MB`;
}

export function formatRelativeDate(ts: number): string {
  try {
    return new Intl.DateTimeFormat(undefined, {
      month: "short",
      day: "numeric",
      hour: "2-digit",
      minute: "2-digit",
    }).format(new Date(ts));
  } catch {
    return "";
  }
}
