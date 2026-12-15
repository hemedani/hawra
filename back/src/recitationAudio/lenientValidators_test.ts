import { assertEquals, assertThrows } from "jsr:@std/assert@^1";
import { create } from "lesan";
import { bootstrapAudioValidator } from "./bootstrapAudio/bootstrapAudio.val.ts";
import { bootstrapSelectedValidator } from "./bootstrapSelected/bootstrapSelected.val.ts";
import { getBootstrapReportValidator } from "./getBootstrapReport/getBootstrapReport.val.ts";
import { getDownloadedAudioReportValidator } from "./getDownloadedAudioReport/getDownloadedAudioReport.val.ts";

/**
 * The Lesan playground sends every input as a string (`set: { ansarian: "1", limit: "2" }`).
 * Lesan validates `validationRunType: "create"` acts with superstruct's `create()`, which applies
 * our coercers, so these validators must accept string flags and string counts and hand the fn
 * real numbers. These tests pin that contract without Mongo or a network.
 */
Deno.test("bootstrapSelected - string flags and counts are parsed to numbers", () => {
  const value = create(
    {
      set: { ansarian: "1", fooladvand: "1", limit: "2" },
      get: { result: "1" },
    },
    bootstrapSelectedValidator(),
  ) as unknown as { set: Record<string, unknown>; get: { result: number } };
  assertEquals(value.set.ansarian, 1);
  assertEquals(value.set.fooladvand, 1);
  assertEquals(value.set.limit, 2);
  assertEquals(value.get.result, 1);
});

Deno.test("bootstrapSelected - real numbers and booleans still pass through", () => {
  const value = create(
    { set: { maleki: 1, shakernejad: 0, concurrency: 4, force: true } },
    bootstrapSelectedValidator(),
  ) as unknown as { set: Record<string, unknown> };
  assertEquals(value.set.maleki, 1);
  assertEquals(value.set.shakernejad, 0);
  assertEquals(value.set.concurrency, 4);
  assertEquals(value.set.force, true);
});

Deno.test("bootstrapSelected - true/false strings work as flags", () => {
  const value = create(
    { set: { makarem: "true", minshawi: "false" } },
    bootstrapSelectedValidator(),
  ) as unknown as { set: Record<string, unknown> };
  assertEquals(value.set.makarem, 1);
  assertEquals(value.set.minshawi, 0);
});

Deno.test("bootstrapSelected - non-numeric and out-of-range flags are still rejected", () => {
  for (const bad of ["yes", "", "2", 2]) {
    assertThrows(() =>
      create({ set: { ansarian: bad } }, bootstrapSelectedValidator())
    );
  }
  assertThrows(() =>
    create(
      { set: { ansarian: 1, limit: "many" } },
      bootstrapSelectedValidator(),
    )
  );
});

Deno.test("bootstrapAudio - string limit and get flag are parsed", () => {
  const value = create(
    {
      set: { method: "lite", limit: "1", concurrency: "3" },
      get: { result: "1" },
    },
    bootstrapAudioValidator(),
  ) as unknown as {
    set: { limit: number; concurrency: number };
    get: { result: number };
  };
  assertEquals(value.set.limit, 1);
  assertEquals(value.set.concurrency, 3);
  assertEquals(value.get.result, 1);
});

Deno.test("report validators - empty get and string numbers are accepted", () => {
  const report = create(
    { set: { runId: "abc", limit: "50" }, get: {} },
    getBootstrapReportValidator(),
  ) as unknown as { set: { limit: number } };
  assertEquals(report.set.limit, 50);

  const files = create(
    { set: { surah: "2", page: "1", limit: "20" }, get: { result: "1" } },
    getDownloadedAudioReportValidator(),
  ) as unknown as {
    set: { surah: number; page: number; limit: number };
    get: { result: number };
  };
  assertEquals(files.set.surah, 2);
  assertEquals(files.set.page, 1);
  assertEquals(files.set.limit, 20);
  assertEquals(files.get.result, 1);
});
