import { bootstrapAudioSetup } from "./bootstrapAudio/mod.ts";
import { bootstrapSelectedSetup } from "./bootstrapSelected/mod.ts";
import { getAudioMirrorStatusSetup } from "./getAudioMirrorStatus/mod.ts";
import { getBootstrapReportSetup } from "./getBootstrapReport/mod.ts";
import { getDownloadedAudioReportSetup } from "./getDownloadedAudioReport/mod.ts";
import { prepareAudioSetup } from "./prepareAudio/mod.ts";

export const recitationAudioSetup = () => {
  getAudioMirrorStatusSetup();
  prepareAudioSetup();
  // Bootstrap (Ghost-only): lite/full, hand-picked editions, run report, per-file report.
  bootstrapAudioSetup();
  bootstrapSelectedSetup();
  getBootstrapReportSetup();
  getDownloadedAudioReportSetup();
};
