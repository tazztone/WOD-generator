export const calculateOneRepMax = (weight, reps) => {
  if (!weight || !reps || weight <= 0 || reps <= 0) return 0;

  const w = Number(weight);
  const r = Number(reps);

  if (isNaN(w) || isNaN(r)) return 0;
  if (r === 1) return w;

  // Epley formula: 1RM = w * (1 + r/30)
  const result = w * (1 + r / 30);

  // Round to nearest integer
  return Math.round(result);
};

export const estimateReps = (percentage) => {
  if (!percentage || percentage <= 0) return 0;
  const p = Math.round(percentage);
  const table = {
    100: 1,
    95: 2,
    90: 4,
    85: 6,
    80: 8,
    75: 10,
    70: 12,
    65: 15,
    60: 20,
    55: 24,
    50: 30,
  };
  if (table[p] !== undefined) return table[p];
  if (p >= 100) return 1;
  return Math.max(1, Math.round(30 * (100 / p - 1)));
};

export const calculatePercentages = (oneRepMax) => {
  if (!oneRepMax || oneRepMax <= 0) return [];

  const percentages = [100, 95, 90, 85, 80, 75, 70, 65, 60, 55, 50];
  return percentages.map((p) => ({
    percentage: p,
    value: Math.round(oneRepMax * (p / 100)),
    reps: estimateReps(p),
  }));
};
