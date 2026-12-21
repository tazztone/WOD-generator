import { describe, it, expect } from 'vitest';
import { TabataStrategy } from './TabataStrategy.js';

describe('TabataStrategy', () => {
  describe('calculateParams', () => {
    it('should correctly calculate params based on duration', () => {
      const config = { duration: 10 };
      const params = TabataStrategy.calculateParams(config);

      expect(params).toEqual({
        template: 'Tabata',
        rounds: 20, // 10 * 2
        timeCap: 10,
      });
    });

    it('should enforce minimum 4-minute Tabata block', () => {
      const config = { duration: 1 };
      const params = TabataStrategy.calculateParams(config);

      expect(params).toEqual({
        template: 'Tabata',
        rounds: 8,
        timeCap: 4,
      });
    });
  });

  describe('scaleReps', () => {
    it('should convert distance/hold strings, cardio machines, and jump rope to Max', () => {
      expect(TabataStrategy.scaleReps('Max', { id: 'pushup' }, 'rx', 4)).toBe('Max');
      expect(TabataStrategy.scaleReps('400m', { id: 'run' }, 'rx', 4)).toBe('Max');
      expect(TabataStrategy.scaleReps('45s', { id: 'plank' }, 'rx', 4)).toBe('Max');
      expect(
        TabataStrategy.scaleReps(
          15,
          { id: 'row', equipment: 'Machine', pattern: 'Cardio' },
          'rx',
          4
        )
      ).toBe('Max');
      expect(TabataStrategy.scaleReps(30, { id: 'du' }, 'rx', 4)).toBe('Max');
      expect(TabataStrategy.scaleReps(40, { id: 'su' }, 'rx', 4)).toBe('Max');
    });

    it('should cap standard movements to 8 reps', () => {
      expect(TabataStrategy.scaleReps(12, { id: 'pushup' }, 'rx', 4)).toBe(8);
      expect(TabataStrategy.scaleReps(5, { id: 'pushup' }, 'rx', 4)).toBe(5);
    });
  });
});
