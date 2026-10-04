import { describe, it, expect } from 'vitest';
import {
  calculateOneRepMax,
  calculatePercentages,
  estimateReps,
  calculateRepsAtWeight,
} from './calculator';

describe('Calculator Engine', () => {
  describe('calculateOneRepMax', () => {
    it('should return 0 for invalid inputs', () => {
      expect(calculateOneRepMax(0, 5)).toBe(0);
      expect(calculateOneRepMax(100, 0)).toBe(0);
      expect(calculateOneRepMax(-10, 5)).toBe(0);
      expect(calculateOneRepMax(null, 5)).toBe(0);
    });

    it('should return the weight itself for 1 rep', () => {
      expect(calculateOneRepMax(100, 1)).toBe(100);
    });

    it('should correctly calculate 1RM using Epley formula', () => {
      // 100 * (1 + 30/30) = 200
      expect(calculateOneRepMax(100, 30)).toBe(200);

      // 100 * (1 + 15/30) = 150
      expect(calculateOneRepMax(100, 15)).toBe(150);

      // 60 * (1 + 10/30) = 60 * 1.333... = 80
      expect(calculateOneRepMax(60, 10)).toBe(80);
    });

    it('should cap reps at 30 to prevent endurance distortion', () => {
      // 100 * (1 + 30/30) = 200, should not exceed even if reps = 50
      expect(calculateOneRepMax(100, 50)).toBe(200);
    });

    it('should round to nearest integer', () => {
      // 100 * (1 + 5/30) = 100 * 1.1666 = 116.666 -> 117
      expect(calculateOneRepMax(100, 5)).toBe(117);
    });

    it('should handle decimal inputs correctly', () => {
      expect(calculateOneRepMax(100.5, 5)).toBe(117);
    });

    it('should handle string numbers correctly', () => {
      expect(calculateOneRepMax('100', '5')).toBe(117);
    });

    it('should return 0 for non-numeric inputs', () => {
      expect(calculateOneRepMax(100, 'abc')).toBe(0);
      expect(calculateOneRepMax('abc', 5)).toBe(0);
      expect(calculateOneRepMax({}, [])).toBe(0);
    });

    it('should return 0 for missing arguments', () => {
      expect(calculateOneRepMax()).toBe(0);
      expect(calculateOneRepMax(100)).toBe(0);
      expect(calculateOneRepMax(undefined, 5)).toBe(0);
    });
  });

  describe('calculateRepsAtWeight', () => {
    it('should return 0 for non-positive or invalid inputs', () => {
      expect(calculateRepsAtWeight(0, 50)).toBe(0);
      expect(calculateRepsAtWeight(100, 0)).toBe(0);
      expect(calculateRepsAtWeight(-100, 50)).toBe(0);
      expect(calculateRepsAtWeight(100, -50)).toBe(0);
      expect(calculateRepsAtWeight('abc', 50)).toBe(0);
      expect(calculateRepsAtWeight(100, 'xyz')).toBe(0);
    });

    it('should return 0 if target weight exceeds 1RM', () => {
      expect(calculateRepsAtWeight(100, 105)).toBe(0);
    });

    it('should return 1 rep if target weight equals 1RM', () => {
      expect(calculateRepsAtWeight(100, 100)).toBe(1);
    });

    it('should calculate achievable reps using inverse Epley', () => {
      // 30 * (100 / 50 - 1) = 30
      expect(calculateRepsAtWeight(100, 50)).toBe(30);

      // 30 * (100 / 75 - 1) = 10
      expect(calculateRepsAtWeight(100, 75)).toBe(10);

      // 30 * (100 / 80 - 1) = 7.5 -> 8
      expect(calculateRepsAtWeight(100, 80)).toBe(8);
    });
  });

  describe('estimateReps', () => {
    it('should return 0 for non-positive percentages', () => {
      expect(estimateReps(0)).toBe(0);
      expect(estimateReps(-10)).toBe(0);
      expect(estimateReps(null)).toBe(0);
      expect(estimateReps(undefined)).toBe(0);
    });

    it('should return 1 for 100% and above', () => {
      expect(estimateReps(100)).toBe(1);
      expect(estimateReps(105)).toBe(1);
    });

    it('should return expected reps for standard percentages', () => {
      expect(estimateReps(100)).toBe(1);
      expect(estimateReps(95)).toBe(2);
      expect(estimateReps(90)).toBe(4);
      expect(estimateReps(85)).toBe(6);
      expect(estimateReps(80)).toBe(8);
      expect(estimateReps(75)).toBe(10);
      expect(estimateReps(70)).toBe(12);
      expect(estimateReps(65)).toBe(15);
      expect(estimateReps(60)).toBe(20);
      expect(estimateReps(55)).toBe(24);
      expect(estimateReps(50)).toBe(30);
    });

    it('should estimate reps for non-standard percentages using formula', () => {
      // 30 * (100 / 88 - 1) = 30 * 0.13636 = 4.09 -> 4
      expect(estimateReps(88)).toBe(4);
    });
  });

  describe('calculatePercentages', () => {
    it('should return empty array for invalid input', () => {
      expect(calculatePercentages(0)).toEqual([]);
      expect(calculatePercentages(-5)).toEqual([]);
    });

    it('should return correct percentages and reps', () => {
      const result = calculatePercentages(100);
      expect(result).toHaveLength(11); // 100 to 50 step 5

      const p100 = result.find((r) => r.percentage === 100);
      expect(p100.value).toBe(100);
      expect(p100.reps).toBe(1);

      const p95 = result.find((r) => r.percentage === 95);
      expect(p95.value).toBe(95);
      expect(p95.reps).toBe(2);

      const p90 = result.find((r) => r.percentage === 90);
      expect(p90.value).toBe(90);
      expect(p90.reps).toBe(4);

      const p75 = result.find((r) => r.percentage === 75);
      expect(p75.value).toBe(75);
      expect(p75.reps).toBe(10);

      const p50 = result.find((r) => r.percentage === 50);
      expect(p50.value).toBe(50);
      expect(p50.reps).toBe(30);
    });
  });
});
