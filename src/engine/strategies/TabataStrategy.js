export const TabataStrategy = {
  calculateParams(config) {
    // Tabata is 20s work / 10s rest = 30s per round
    const duration = Math.max(4, config.duration || 4);
    return {
      template: 'Tabata',
      rounds: duration * 2,
      timeCap: duration,
    };
  },

  scaleReps(baseReps, exercise, _difficulty, _duration) {
    // Tabata intervals are 20s max-effort sprints; distance runs or high-rep blocks aren't realistic
    if (typeof baseReps === 'string') {
      if (baseReps.endsWith('m') || baseReps.endsWith('ft') || baseReps.endsWith('s')) {
        return 'Max';
      }
      return baseReps;
    }

    if (typeof baseReps !== 'number') return 'Max';

    if (exercise?.equipment === 'Machine' && exercise?.pattern === 'Cardio') {
      return 'Max';
    }

    if (exercise?.id === 'du' || exercise?.id === 'su') {
      return 'Max';
    }

    return Math.min(baseReps, 8);
  },
};
