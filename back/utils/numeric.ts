import { boolean, coerce, enums, number, optional, string, union } from "lesan";

/**
 * Lenient numeric validators for act inputs.
 *
 * The Lesan playground (and hand-written JSON from an operator) sends every field as a string:
 * `{ limit: "5", fooladvand: "1" }`. A strict `number()` / `enums([0, 1])` rejects that with
 * "Expected a number, but received: \"5\"" — correct JSON typing, useless in the one place these
 * acts are actually invoked. Lesan runs `validationRunType: "create"` acts through superstruct's
 * `create()`, which applies coercers, so the string is parsed to a number before the fn sees it.
 *
 * Only genuinely numeric input is coerced: an empty or non-numeric string is left as-is so the
 * validator still reports it instead of silently turning `""` into `0`.
 */

export const numeric = () =>
  coerce(number(), string(), (value) => {
    const trimmed = (value as string).trim();
    if (trimmed === "") return value;
    const parsed = Number(trimmed);
    return Number.isNaN(parsed) ? value : parsed;
  });

/**
 * A 0/1 flag that accepts `1`, `"1"`, `true`, `"true"` (and the zero forms) and coerces to `0`/`1`.
 * Anything else fails validation as a normal enum error.
 */
export const flag = () =>
  coerce(
    enums([0, 1]),
    union([string(), boolean()]),
    (value) => {
      if (value === true || value === "true") return 1;
      if (value === false || value === "false") return 0;
      const trimmed = typeof value === "string" ? value.trim() : "";
      if (trimmed === "") return value;
      const parsed = Number(trimmed);
      return Number.isNaN(parsed) ? value : parsed;
    },
  );

/** The optional form of [flag], which is what validators almost always want. */
export const optionalFlag = () => optional(flag());
