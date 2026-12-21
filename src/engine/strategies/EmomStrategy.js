export const EmomStrategy = {
  calculateParams(config) {
    return {
      template: 'EMOM',
      rounds: config.duration,
      timeCap: config.duration,
    };
  },

  scaleReps(baseReps, exercise, _difficulty, _duration) {
    if (typeof baseReps === 'string') {
      // Ensure running/distance intervals remain achievable within ~45s of a 60s minute
      if (exercise?.id === 'run' || exercise?.id === 'shuttle_run') {
        const match = baseReps.match(/^(\d+)/);
        const dist = match ? parseInt(match[1], 10) : 200;
        if (dist > 200) return '200m';
      }
      return baseReps;
    }

    if (typeof baseReps !== 'number') return baseReps;

    // Cardio machine calories should be sprintable within ~40s
    if (exercise?.equipment === 'Machine' && exercise?.pattern === 'Cardio') {
      return Math.min(baseReps, 12);
    }

    // Jump rope stays high-rep to fill the minute
    if (exercise?.id === 'du' || exercise?.id === 'su') {
      return Math.min(baseReps, exercise.id === 'du' ? 40 : 60);
    }

    // Standard movements capped so work finishes with rest remaining inside the minute
    if (baseReps > 10) {
      return 10;
    }

    return baseReps;
  },
};
