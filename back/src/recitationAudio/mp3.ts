/**
 * Cheap sanity check that a byte buffer is **an audio container**, not an error page.
 *
 * This exists because HTTP status codes are not evidence. A captive portal, a CDN error page or a
 * truncated HTML redirect all answer `200 OK` with a body, and a downloader that only checks the
 * status code will happily save 4 KB of HTML as `002.mp3`. The device then plays silence and nobody
 * knows why. Checking the first bytes costs nothing and turns that into a named failure at fetch time.
 *
 * ## Why this is not just an MP3 check
 *
 * The file is named `mp3.ts` because the archive is essentially all MP3, but the *rule* the mirror
 * needs is "is this audio?", and the two diverged in practice: `almuiqly-murattal-ayah-mobin` verse
 * 2:1 is served by the KetabMobin archive with `content-type: audio/mpeg` while its bytes are a
 * `RIFF….WAVE` file. A check that only accepted MPEG would have thrown away a verse the user can
 * hear; a check that accepted anything with two bytes that *looked* like a frame sync accepted the
 * WAV by accident. Both are wrong, so the function now names the container it found and the mirror
 * records it.
 *
 * ## The frame window
 *
 * The MPEG scan only looks at the first few bytes. Scanning a whole 4 KB block for `0xFF` followed
 * by three set bits is a false-positive machine: in raw PCM (a WAV's body) that pattern occurs by
 * chance roughly once every 30 bytes, so a 4 KB scan accepts almost any binary blob — which is
 * exactly the "200 OK with garbage" case the check exists to catch. A real MP3 either opens with an
 * `ID3` tag or with its first frame at offset 0; a handful of bytes of padding is the whole reason
 * the window is not zero.
 */

const ID3 = [0x49, 0x44, 0x33];
const RIFF = [0x52, 0x49, 0x46, 0x46];
const WAVE = [0x57, 0x41, 0x56, 0x45];
const OGG = [0x4f, 0x67, 0x67, 0x53];
const FLAC = [0x66, 0x4c, 0x61, 0x43];

/** How far from the start a first MPEG frame may sit before it stops being a real MP3. */
const FRAME_WINDOW = 16;

export type AudioContainer = "mp3" | "wav" | "ogg" | "flac" | "unknown";

const matches = (head: Uint8Array, signature: number[], at = 0): boolean =>
  head.length >= at + signature.length &&
  signature.every((byte, index) => head[at + index] === byte);

/** An MPEG frame header: eleven set bits, with version and layer not set to reserved values. */
const hasFrameSync = (head: Uint8Array): boolean => {
  const limit = Math.min(head.length - 2, FRAME_WINDOW);
  for (let i = 0; i <= limit; i++) {
    if (head[i] !== 0xff) continue;
    const second = head[i + 1];
    if ((second & 0xe0) !== 0xe0) continue;
    const version = (second >> 3) & 0x03;
    const layer = (second >> 1) & 0x03;
    // version 0b01 and layer 0b00 are reserved: not a real frame header.
    if (version !== 0b01 && layer !== 0b00) return true;
  }
  return false;
};

/** Names the audio container [head] opens with, or `unknown` when it is not recognisable audio. */
export const detectAudioContainer = (head: Uint8Array): AudioContainer => {
  if (matches(head, ID3) || hasFrameSync(head)) return "mp3";
  // `RIFF....WAVE` — the four bytes at offset 8 say which RIFF flavour; only WAVE is audio.
  if (matches(head, RIFF) && matches(head, WAVE, 8)) return "wav";
  if (matches(head, OGG)) return "ogg";
  if (matches(head, FLAC)) return "flac";
  return "unknown";
};

/** The MIME type a container is reported under in `audioFile.contentType`. */
export const audioMimeType = (container: AudioContainer): string =>
  ({
    mp3: "audio/mpeg",
    wav: "audio/wave",
    ogg: "audio/ogg",
    flac: "audio/flac",
    unknown: "application/octet-stream",
  })[container];

/** True when [head] is recognisable audio of any of the containers above. */
export const looksLikeAudio = (head: Uint8Array): boolean =>
  detectAudioContainer(head) !== "unknown";
