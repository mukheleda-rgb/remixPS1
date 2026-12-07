import { test } from "node:test";
import assert from "node:assert/strict";
import { compute, computeFlow, flowGrandTotal, emptyLevels, TANK_KEYS, M3_TO_BARREL } from "../src/lib/calculations";

test("empty readings do not produce a stock estimate", () => {
  const [row] = compute([{ id: "a", hour: "00:00", levels: emptyLevels() }]);
  assert.equal(row.totalStockM3, null);
  assert.equal(row.freeVolumeM3, null);
});

test("level differences preserve sign and missing values", () => {
  const key = TANK_KEYS[0];
  const other = TANK_KEYS[1];
  const rows = compute([
    { id: "a", hour: "00:00", levels: { [key]: 1000 } },
    { id: "b", hour: "02:00", levels: { [key]: 990, [other]: 500 } },
  ]);
  assert.equal(rows[1].diffs[key], -10);
  assert.equal(rows[1].diffs[other], null);
});

test("reported barrel value agrees with cubic metre value", () => {
  const [row] = compute([{ id: "a", hour: "00:00", levels: { [TANK_KEYS[0]]: 1000 } }]);
  assert.notEqual(row.totalStockM3, null);
  assert.equal(row.totalStockBarrel, row.totalStockM3! * M3_TO_BARREL);
});

test("flow accumulation retains explicit zero and sums intervals", () => {
  const rows = computeFlow([
    { id: "a", hour: "02:00", values: { A: 12, B: 0 } },
    { id: "b", hour: "04:00", values: { A: 8, B: 5 } },
  ], ["A", "B"]);
  assert.equal(rows[0].values.B, 0);
  assert.equal(rows[1].accum.A, 20);
  assert.equal(flowGrandTotal(rows, ["A", "B"]), 25);
});
