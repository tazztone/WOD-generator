import { describe, it, expect } from 'vitest';
import { EmomStrategy } from './EmomStrategy.js';

describe('EmomStrategy', () => {
  describe('calculateParams', () => {
    it('should return correct template parameters based on config duration', () => {
      const config = { duration: 15 };
      const params = EmomStrategy.calculateParams(config);

      expect(params).toEqual({
        template: 'EMOM',
        rounds: 15,
        timeCap: 15,
      });
    });
  });

  describe('scaleReps', () => {
    it('should return non-distance string reps as-is and cap runs to 200m', () => {
      expect(EmomStrategy.scaleReps('Max', {}, 'rx', 15)).toBe('Max');
      expect(EmomStrategy.scaleReps('AMRAP', {}, 'scaled', 10)).toBe('AMRAP');
      expect(EmomStrategy.scaleReps('400m', { id: 'run' }, 'rx', 15)).toBe('200m');
      expect(EmomStrategy.scaleReps('200m', { id: 'run' }, 'rx', 15)).toBe('200m');
    });

    it('should cap cardio machines at 12 calories', () => {
      expect(
        EmomStrategy.scaleReps(15, { id: 'row', equipment: 'Machine', pattern: 'Cardio' }, 'rx', 10)
      ).toBe(12);
      expect(
        EmomStrategy.scaleReps(8, { id: 'row', equipment: 'Machine', pattern: 'Cardio' }, 'rx', 10)
      ).toBe(8);
    });

    it('should cap jump rope reps at 40 (du) and 60 (su)', () => {
      expect(EmomStrategy.scaleReps(10, { id: 'du', pattern: 'Cardio' }, 'rx', 10)).toBe(10);
      expect(EmomStrategy.scaleReps(60, { id: 'du', pattern: 'Cardio' }, 'rx', 10)).toBe(40);
      expect(EmomStrategy.scaleReps(14, { id: 'su', pattern: 'Cardio' }, 'rx', 10)).toBe(14);
      expect(EmomStrategy.scaleReps(80, { id: 'su', pattern: 'Cardio' }, 'rx', 10)).toBe(60);
    });

    it('should cap standard movements at 10 reps if baseReps > 10', () => {
      expect(EmomStrategy.scaleReps(13, { id: 'thrusters', pattern: 'Squat' }, 'rx', 10)).toBe(10);
      expect(EmomStrategy.scaleReps(15, { id: 'pullups', pattern: 'Pull' }, 'rx', 10)).toBe(10);
      expect(EmomStrategy.scaleReps(14, { id: 'clean', pattern: 'Weightlifting' }, 'rx', 10)).toBe(
        10
      );
      expect(EmomStrategy.scaleReps(10, { id: 'thrusters', pattern: 'Squat' }, 'rx', 10)).toBe(10);
      expect(EmomStrategy.scaleReps(5, { id: 'clean', pattern: 'Weightlifting' }, 'rx', 10)).toBe(
        5
      );
    });
  });
});
