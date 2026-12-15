import { bootstrapAudioSetup } from "./bootstrapAudio/mod.ts";
import { getAudioMirrorStatusSetup } from "./getAudioMirrorStatus/mod.ts";
import { getBootstrapReportSetup } from "./getBootstrapReport/mod.ts";
import { getDownloadedAudioReportSetup } from "./getDownloadedAudioReport/mod.ts";
import { prepareAudioSetup } from "./prepareAudio/mod.ts";

export const recitationAudioSetup = () => {
  getAudioMirrorStatusSetup();
  prepareAudioSetup();
  // Bootstrap (Ghost-only): start a lite/full run, read the run report, read the per-file report.
  bootstrapAudioSetup();
  getBootstrapReportSetup();
  getDownloadedAudioReportSetup();
};
