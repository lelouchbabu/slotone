import {
  ALL_PERIODS,
  NitcSlotDefinition,
  PERIOD_MAP,
  PeriodId,
  WeekdayKey,
} from "./models.js";

export const WEEKDAYS: WeekdayKey[] = ["MON", "TUE", "WED", "THU", "FRI"];

const STOP_WORDS = new Set(["and", "of", "for", "the", "to", "in", "with", "&", "-", "–"]);

export function getShortSubjectLabel(name: string): string {
  const clean = name.trim().replace(/\s+/g, " ");
  if (!clean) return "SUB";
  if (clean.length <= 8) return clean;

  const words = clean.split(" ").filter((w) => w.length > 0 && !STOP_WORDS.has(w.toLowerCase()));
  if (words.length === 0) return clean.slice(0, 6).toUpperCase();

  const lastWord = words[words.length - 1];
  const isLab = lastWord.toLowerCase() === "lab" || lastWord.toLowerCase() === "laboratory";

  if (isLab && words.length > 1) {
    const prefixWords = words.slice(0, -1);
    const prefix =
      prefixWords.length === 1 && prefixWords[0].length <= 4
        ? prefixWords[0].toUpperCase()
        : prefixWords
            .map((w) => (w.length <= 3 && w === w.toUpperCase() ? w : w[0].toUpperCase()))
            .join("")
            .slice(0, 4);
    return `${prefix} LAB`;
  }

  if (words.length === 1) {
    return words[0].slice(0, 7);
  }

  return words
    .map((w) => {
      if (w.toLowerCase() === "database") return "DB";
      if (w.length <= 3 && w === w.toUpperCase()) return w;
      return w[0].toUpperCase();
    })
    .join("")
    .slice(0, 5);
}

export function getPeriodTimeRange(periodId: PeriodId, spanPeriods = 1): string {
  const start = PERIOD_MAP[periodId];
  if (spanPeriods <= 1) return start.label;
  const endIdx = Math.min(start.index + spanPeriods - 1, ALL_PERIODS.length - 1);
  const end = ALL_PERIODS[endIdx];
  return `${start.startTime} – ${end.endTime}`;
}

export function getCoveredPeriods(periodId: PeriodId, spanPeriods = 1): PeriodId[] {
  const startIdx = PERIOD_MAP[periodId].index;
  const out: PeriodId[] = [];
  for (let i = 0; i < spanPeriods; i++) {
    const idx = startIdx + i;
    if (idx >= 0 && idx < ALL_PERIODS.length) {
      out.push(ALL_PERIODS[idx].id);
    }
  }
  return out;
}

export const SLOT_SYSTEM_1: NitcSlotDefinition[] = [
  // Core Morning Theory & 4th-Credit (+)
  {
    code: "A1",
    category: "CORE",
    description: "Mon 09:00 · Thu 11:00 · Fri 10:00",
    cells: [
      { day: "MON", periodId: "P2", spanPeriods: 1 },
      { day: "THU", periodId: "P4", spanPeriods: 1 },
      { day: "FRI", periodId: "P3", spanPeriods: 1 },
    ],
  },
  {
    code: "A1+",
    category: "PLUS",
    baseSlot: "A1",
    description: "Wed 12:00 (A1 Tutorial / 4th Credit)",
    cells: [{ day: "WED", periodId: "P5", spanPeriods: 1 }],
  },
  {
    code: "B1",
    category: "CORE",
    description: "Mon 10:00 · Tue 09:00 · Fri 11:00",
    cells: [
      { day: "MON", periodId: "P3", spanPeriods: 1 },
      { day: "TUE", periodId: "P2", spanPeriods: 1 },
      { day: "FRI", periodId: "P4", spanPeriods: 1 },
    ],
  },
  {
    code: "B1+",
    category: "PLUS",
    baseSlot: "B1",
    description: "Thu 12:00 (B1 Tutorial / 4th Credit)",
    cells: [{ day: "THU", periodId: "P5", spanPeriods: 1 }],
  },
  {
    code: "C1",
    category: "CORE",
    description: "Mon 11:00 · Tue 10:00 · Wed 09:00",
    cells: [
      { day: "MON", periodId: "P4", spanPeriods: 1 },
      { day: "TUE", periodId: "P3", spanPeriods: 1 },
      { day: "WED", periodId: "P2", spanPeriods: 1 },
    ],
  },
  {
    code: "C1+",
    category: "PLUS",
    baseSlot: "C1",
    description: "Fri 12:00 (C1 Tutorial / 4th Credit)",
    cells: [{ day: "FRI", periodId: "P5", spanPeriods: 1 }],
  },
  {
    code: "D1",
    category: "CORE",
    description: "Tue 11:00 · Wed 10:00 · Thu 09:00",
    cells: [
      { day: "TUE", periodId: "P4", spanPeriods: 1 },
      { day: "WED", periodId: "P3", spanPeriods: 1 },
      { day: "THU", periodId: "P2", spanPeriods: 1 },
    ],
  },
  {
    code: "D1+",
    category: "PLUS",
    baseSlot: "D1",
    description: "Mon 12:00 (D1 Tutorial / 4th Credit)",
    cells: [{ day: "MON", periodId: "P5", spanPeriods: 1 }],
  },
  {
    code: "E1",
    category: "CORE",
    description: "Wed 11:00 · Thu 10:00 · Fri 09:00",
    cells: [
      { day: "WED", periodId: "P4", spanPeriods: 1 },
      { day: "THU", periodId: "P3", spanPeriods: 1 },
      { day: "FRI", periodId: "P2", spanPeriods: 1 },
    ],
  },
  {
    code: "E1+",
    category: "PLUS",
    baseSlot: "E1",
    description: "Tue 12:00 (E1 Tutorial / 4th Credit)",
    cells: [{ day: "TUE", periodId: "P5", spanPeriods: 1 }],
  },

  // Early / Late-Bird & Open Elective Slots (08:00 & 17:00)
  {
    code: "F",
    category: "ELECTIVE",
    description: "Mon 08:00 · Tue 17:00 · Thu 08:00",
    cells: [
      { day: "MON", periodId: "P1", spanPeriods: 1 },
      { day: "TUE", periodId: "P10", spanPeriods: 1 },
      { day: "THU", periodId: "P1", spanPeriods: 1 },
    ],
  },
  {
    code: "F+",
    category: "PLUS",
    baseSlot: "F",
    description: "Fri 17:00 (F Tutorial / 4th Credit)",
    cells: [{ day: "FRI", periodId: "P10", spanPeriods: 1 }],
  },
  {
    code: "G",
    category: "ELECTIVE",
    description: "Mon 17:00 · Wed 08:00 · Thu 17:00",
    cells: [
      { day: "MON", periodId: "P10", spanPeriods: 1 },
      { day: "WED", periodId: "P1", spanPeriods: 1 },
      { day: "THU", periodId: "P10", spanPeriods: 1 },
    ],
  },
  {
    code: "H",
    category: "ELECTIVE",
    description: "Tue 08:00 · Wed 17:00 · Fri 08:00",
    cells: [
      { day: "TUE", periodId: "P1", spanPeriods: 1 },
      { day: "WED", periodId: "P10", spanPeriods: 1 },
      { day: "FRI", periodId: "P1", spanPeriods: 1 },
    ],
  },

  // Afternoon 3-Hour Lab Blocks (14:00 – 16:50)
  {
    code: "P1",
    category: "LAB",
    description: "Mon 14:00 – 16:50 (3-hr Lab)",
    cells: [{ day: "MON", periodId: "P7", spanPeriods: 3 }],
  },
  {
    code: "Q1",
    category: "LAB",
    description: "Tue 14:00 – 16:50 (3-hr Lab)",
    cells: [{ day: "TUE", periodId: "P7", spanPeriods: 3 }],
  },
  {
    code: "R1",
    category: "LAB",
    description: "Wed 14:00 – 16:50 (3-hr Lab)",
    cells: [{ day: "WED", periodId: "P7", spanPeriods: 3 }],
  },
  {
    code: "S1",
    category: "LAB",
    description: "Thu 14:00 – 16:50 (3-hr Lab)",
    cells: [{ day: "THU", periodId: "P7", spanPeriods: 3 }],
  },
  {
    code: "T1",
    category: "LAB",
    description: "Fri 14:00 – 16:50 (3-hr Lab)",
    cells: [{ day: "FRI", periodId: "P7", spanPeriods: 3 }],
  },

  // Afternoon Sub-Slots (15:00 – 16:50)
  { code: "PA1", category: "EVENING", description: "Mon 15:00", cells: [{ day: "MON", periodId: "P8", spanPeriods: 1 }] },
  { code: "PB1", category: "EVENING", description: "Mon 16:00", cells: [{ day: "MON", periodId: "P9", spanPeriods: 1 }] },
  { code: "QA1", category: "EVENING", description: "Tue 15:00", cells: [{ day: "TUE", periodId: "P8", spanPeriods: 1 }] },
  { code: "QB1", category: "EVENING", description: "Tue 16:00", cells: [{ day: "TUE", periodId: "P9", spanPeriods: 1 }] },
  { code: "RA1", category: "EVENING", description: "Wed 15:00", cells: [{ day: "WED", periodId: "P8", spanPeriods: 1 }] },
  { code: "RB1", category: "EVENING", description: "Wed 16:00", cells: [{ day: "WED", periodId: "P9", spanPeriods: 1 }] },
  { code: "SA1", category: "EVENING", description: "Thu 15:00", cells: [{ day: "THU", periodId: "P8", spanPeriods: 1 }] },
  { code: "SB1", category: "EVENING", description: "Thu 16:00", cells: [{ day: "THU", periodId: "P9", spanPeriods: 1 }] },
  { code: "TA1", category: "EVENING", description: "Fri 15:00", cells: [{ day: "FRI", periodId: "P8", spanPeriods: 1 }] },
  { code: "TB1", category: "EVENING", description: "Fri 16:00", cells: [{ day: "FRI", periodId: "P9", spanPeriods: 1 }] },
];

export const SLOT_MAP: Record<string, NitcSlotDefinition> = Object.fromEntries(
  SLOT_SYSTEM_1.map((s) => [s.code, s]),
);

export const STANDARD_MATRIX_SLOT_LABELS: Record<WeekdayKey, Record<PeriodId, string>> = {
  MON: {
    P1: "F", P2: "A1", P3: "B1", P4: "C1", P5: "D1+",
    P7: "P1", P8: "P1 / PA1", P9: "P1 / PB1", P10: "G",
  },
  TUE: {
    P1: "H", P2: "B1", P3: "C1", P4: "D1", P5: "E1+",
    P7: "Q1", P8: "Q1 / QA1", P9: "Q1 / QB1", P10: "F",
  },
  WED: {
    P1: "G", P2: "C1", P3: "D1", P4: "E1", P5: "A1+",
    P7: "R1", P8: "R1 / RA1", P9: "R1 / RB1", P10: "H",
  },
  THU: {
    P1: "F", P2: "D1", P3: "E1", P4: "A1", P5: "B1+",
    P7: "S1", P8: "S1 / SA1", P9: "S1 / SB1", P10: "G",
  },
  FRI: {
    P1: "H", P2: "E1", P3: "A1", P4: "B1", P5: "C1+",
    P7: "T1", P8: "T1 / TA1", P9: "T1 / TB1", P10: "F+",
  },
};
