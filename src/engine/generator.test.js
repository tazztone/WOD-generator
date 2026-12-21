import { describe, it, expect } from 'vitest';
import { generateWorkout, isExerciseValid } from './generator';
import { getReps } from './scaling';
import { EXERCISE_DB } from '../data/exercises';

describe('Generator Engine', () => {
  it('should generate a workout structure', () => {
    const config = {
      duration: 15,
      difficulty: 'Rx',
      focus: 'Balanced',
      templateType: 'Random',
      includeStrength: false,
      numExercises: 3,
      avoid: [],
      equipment: { barbell: true, dumbbell: true, pullupBar: true, machine: true },
    };

    const workout = generateWorkout(config);
    expect(workout).toHaveProperty('template');
    expect(workout).toHaveProperty('timeCap');
    expect(workout).toHaveProperty('exercises');
    expect(workout.exercises).toHaveLength(3);
  });

  it('should respect equipment filters', () => {
    const config = {
      difficulty: 'Rx',
      avoid: [],
      equipment: { barbell: false, dumbbell: false, pullupBar: false, machine: false }, // Bodyweight only
    };

    // Test specific exercises
    const barbellEx = EXERCISE_DB.find((e) => e.equipment === 'Barbell');
    expect(isExerciseValid(barbellEx, config)).toBe(false);

    const bodyweightEx = EXERCISE_DB.find((e) => e.equipment === 'Bodyweight');
    expect(isExerciseValid(bodyweightEx, config)).toBe(true);
  });

  it('should respect injury avoidance (Shoulders)', () => {
    const config = {
      difficulty: 'Rx',
      avoid: ['Shoulders'],
      equipment: {
        barbell: true,
        dumbbell: true,
        pullupBar: true,
        machine: true,
        bodyweight: true,
      },
    };

    const shoulderEx = EXERCISE_DB.find((e) => e.tags.includes('shoulders'));
    expect(isExerciseValid(shoulderEx, config)).toBe(false);

    const legEx = EXERCISE_DB.find(
      (e) => !e.tags.includes('shoulders') && !e.tags.includes('overhead')
    );
    if (legEx) expect(isExerciseValid(legEx, config)).toBe(true);
  });

  it('should respect injury avoidance (Knees)', () => {
    const config = {
      difficulty: 'Rx',
      avoid: ['Knees'],
      equipment: {
        barbell: true,
        dumbbell: true,
        pullupBar: true,
        machine: true,
        bodyweight: true,
      },
    };

    const kneeEx = EXERCISE_DB.find((e) => e.tags.includes('knees'));
    expect(isExerciseValid(kneeEx, config)).toBe(false);
  });

  it('should scale reps for beginners', () => {
    const ex = { name: 'Push-Up', intensity: 'Low', equipment: 'Bodyweight' };

    const rxReps = getReps(ex, 'Rx', 'AMRAP', 15);
    const scaledReps = getReps(ex, 'Beginner', 'AMRAP', 15);

    expect(scaledReps).toBeLessThan(rxReps);
  });

  it('should report shortfall metadata and ISO generatedAt', () => {
    const config = {
      duration: 15,
      difficulty: 'Rx',
      focus: 'Balanced',
      templateType: 'AMRAP',
      includeStrength: false,
      numExercises: 3,
      avoid: [],
      equipment: { barbell: true, dumbbell: true, pullupBar: true, machine: true },
    };

    const workout = generateWorkout(config);
    expect(workout.requestedCount).toBe(3);
    expect(workout.shortfall).toBe(3 - workout.exercises.length);
    expect(workout.shortfall).toBe(0);
    expect(typeof workout.generatedAt).toBe('string');
  });

  it('should not mutate the input config object', () => {
    const config = {
      duration: 15,
      difficulty: 'Rx',
      focus: 'Balanced',
      templateType: 'AMRAP',
      includeStrength: false,
      numExercises: 3,
      avoid: ['Shoulders'],
      equipment: { barbell: true, dumbbell: true, pullupBar: true, machine: true },
    };
    const snapshot = JSON.parse(JSON.stringify(config));

    generateWorkout(config);

    // No derived keys (e.g. forbiddenTagsSet) may leak onto caller state,
    // and nested objects must be untouched.
    expect(config).toEqual(snapshot);
    expect(config).not.toHaveProperty('forbiddenTagsSet');
  });

  it('should handle specialized exercise logic (SU, Wall Sit)', () => {
    const su = { id: 'su', name: 'Single Unders', intensity: 'Low', equipment: 'Bodyweight' };
    const du = { id: 'du', name: 'Double Unders', intensity: 'High', equipment: 'Bodyweight' };
    const wallSit = { id: 'wall_sit', name: 'Wall Sit', intensity: 'Low', equipment: 'Bodyweight' };

    expect(getReps(su, 'Rx', 'AMRAP', 15)).toBe(60);
    expect(getReps(du, 'Rx', 'AMRAP', 15)).toBe(40);
    expect(getReps(wallSit, 'Rx', 'AMRAP', 15)).toBe('45s');
  });

  it('never leaks Dumbbell substitutions into Gymnastics + Beginner workouts', () => {
    const config = {
      duration: 20,
      difficulty: 'Beginner',
      focus: 'Gymnastics',
      templateType: 'AMRAP',
      includeStrength: false,
      numExercises: 5,
      avoid: [],
      equipment: {
        barbell: true,
        dumbbell: true,
        kettlebell: true,
        pullupBar: true,
        rings: true,
        box: true,
        jumpRope: true,
        machine: true,
      },
    };
    const heavy = new Set(['Barbell', 'Dumbbell', 'Kettlebell', 'Machine']);
    for (let i = 0; i < 20; i++) {
      const workout = generateWorkout(config);
      for (const item of workout.exercises) {
        expect(heavy.has(item.exercise.equipment)).toBe(false);
        expect(item.exercise.id).not.toBe('push_press_db');
      }
      if (workout.buyIn) {
        expect(heavy.has(workout.buyIn.exercise.equipment)).toBe(false);
      }
    }
  });

  it('never repeats exercise IDs or the buy-in inside the workout', () => {
    const config = {
      duration: 20,
      difficulty: 'Beginner',
      focus: 'Balanced',
      templateType: 'AMRAP',
      includeStrength: false,
      numExercises: 5,
      avoid: [],
      equipment: {
        barbell: true,
        dumbbell: true,
        kettlebell: true,
        pullupBar: true,
        rings: true,
        box: true,
        jumpRope: true,
        machine: true,
      },
    };
    for (let i = 0; i < 20; i++) {
      const workout = generateWorkout(config);
      const ids = workout.exercises.map((e) => e.exercise.id);
      expect(new Set(ids).size).toBe(ids.length);
      if (workout.buyIn) {
        expect(ids).not.toContain(workout.buyIn.exercise.id);
      }
    }
  });
});
