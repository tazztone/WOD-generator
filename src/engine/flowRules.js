// Rules for generating warmups and injury/equipment-safe accessory strength templates
import { INJURY_MAP } from '../data/exercises.js';

const CALF_RAISE_REGEX = /run|jump|^du$/;

const STRENGTH_CANDIDATES = {
  benchPress: {
    nameKey: 'benchPress',
    sets: '5 x 5',
    noteKey: 'heavyForm',
    equipment: 'Barbell',
    tags: ['shoulders', 'push'],
  },
  floorPress: {
    nameKey: 'floorPress',
    sets: '4 x 8',
    noteKey: 'building',
    equipment: 'Dumbbell',
    tags: ['shoulders', 'push'],
  },
  overheadSquat: {
    nameKey: 'overheadSquat',
    sets: '5 x 3',
    noteKey: 'tightCore',
    equipment: 'Barbell',
    tags: ['shoulders', 'overhead', 'knees', 'back', 'heavy'],
  },
  gobletSquat: {
    nameKey: 'gobletSquat',
    sets: '4 x 8',
    noteKey: 'uprightTorso',
    equipment: 'DumbbellOrKB',
    tags: ['knees', 'legs'],
  },
  powerClean: {
    nameKey: 'powerClean',
    sets: '5 x 3',
    noteKey: 'explosiveHips',
    equipment: 'Barbell',
    tags: ['shoulders', 'back', 'heavy', 'impact', 'knees'],
  },
  sumoDeadlift: {
    nameKey: 'sumoDeadlift',
    sets: '4 x 8',
    noteKey: 'heavyForm',
    equipment: 'DumbbellOrKB',
    tags: ['back', 'heavy', 'hinge'],
  },
  deadlift: {
    nameKey: 'deadlift',
    sets: '5 x 3',
    noteKey: 'heavyForm',
    equipment: 'Barbell',
    tags: ['back', 'heavy', 'hinge'],
  },
  backSquat: {
    nameKey: 'backSquat',
    sets: '5 x 5',
    noteKey: 'building',
    equipment: 'Barbell',
    tags: ['knees', 'back', 'heavy', 'legs'],
  },
  frontSquat: {
    nameKey: 'frontSquat',
    sets: '5 x 3',
    noteKey: 'uprightTorso',
    equipment: 'Barbell',
    tags: ['knees', 'shoulders', 'heavy', 'legs'],
  },
  pushPress: {
    nameKey: 'pushPress',
    sets: '4 x 6',
    noteKey: 'explosiveHips',
    equipment: 'Barbell',
    tags: ['shoulders', 'overhead', 'heavy'],
  },
  romanianDeadlift: {
    nameKey: 'romanianDeadlift',
    sets: '4 x 8',
    noteKey: 'controlledDescent',
    equipment: 'Barbell',
    tags: ['back', 'heavy', 'hinge'],
  },
  strictPress: {
    nameKey: 'strictPress',
    sets: '4 x 8',
    noteKey: 'tightCore',
    equipment: 'Barbell',
    tags: ['shoulders', 'overhead'],
  },
  // Bodyweight & joint-friendly strength fallbacks
  gluteBridge: {
    nameKey: 'gluteBridge',
    sets: '4 x 12',
    noteKey: 'controlledDescent',
    equipment: 'None',
    tags: ['glutes', 'core'],
  },
  tempoPushup: {
    nameKey: 'tempoPushup',
    sets: '4 x 10',
    noteKey: 'controlledDescent',
    equipment: 'None',
    tags: ['shoulders', 'push'],
  },
  splitSquat: {
    nameKey: 'splitSquat',
    sets: '4 x 8 / side',
    noteKey: 'uprightTorso',
    equipment: 'None',
    tags: ['knees', 'legs'],
  },
  invertedRow: {
    nameKey: 'invertedRow',
    sets: '4 x 10',
    noteKey: 'tightCore',
    equipment: 'PullupOrRings',
    tags: ['pull', 'core'],
  },
  deadBugHold: {
    nameKey: 'deadBugHold',
    sets: '3 x 45s',
    noteKey: 'tightCore',
    equipment: 'None',
    tags: ['core'],
  },
};

const SAFE_FALLBACK_ORDER = [
  'gluteBridge',
  'deadBugHold',
  'gobletSquat',
  'splitSquat',
  'invertedRow',
  'tempoPushup',
  'floorPress',
  'benchPress',
];

function getForbiddenTags(config) {
  if (config?.forbiddenTagsSet instanceof Set) return config.forbiddenTagsSet;
  const set = new Set();
  if (Array.isArray(config?.avoid)) {
    config.avoid.forEach((area) => {
      const tags = INJURY_MAP[area];
      if (tags) tags.forEach((t) => set.add(t));
    });
  }
  return set;
}

function hasEquipmentForStrength(candidate, equipment = {}) {
  switch (candidate.equipment) {
    case 'None':
      return true;
    case 'Barbell':
      return !!equipment.barbell;
    case 'Dumbbell':
      return !!equipment.dumbbell;
    case 'DumbbellOrKB':
      return !!equipment.dumbbell || !!equipment.kettlebell;
    case 'PullupOrRings':
      return !!equipment.pullupBar || !!equipment.rings;
    default:
      return true;
  }
}

function isStrengthCandidateValid(candidate, equipment, forbiddenTags) {
  if (!candidate) return false;
  if (!hasEquipmentForStrength(candidate, equipment)) return false;
  if (forbiddenTags.size > 0 && candidate.tags.some((t) => forbiddenTags.has(t))) {
    return false;
  }
  return true;
}

function toStrengthResult(candidate) {
  return {
    nameKey: candidate.nameKey,
    sets: candidate.sets,
    noteKey: candidate.noteKey,
    equipment: candidate.equipment,
  };
}

export const generateWarmupLogic = (exercises, config = {}) => {
  if (config.includeWarmup === false) return [];

  const moves = new Set();
  const duration = config.warmupDuration || 3;
  const intensity = config.warmupIntensity || 'Easy';

  if (duration === 3 && intensity === 'Easy') {
    moves.add('cardioEasy');
  } else {
    moves.add(`dynamicCardio|${duration}|${intensity}`);
  }

  exercises.forEach((slot) => {
    const { pattern, id } = slot.exercise;
    if (pattern === 'Squat') moves.add('airSquats');
    if (pattern === 'Hinge') moves.add('hingeWarmup');
    if (pattern === 'Push') moves.add('pushWarmup');
    if (pattern === 'Pull') moves.add('pullWarmup');
    if (!moves.has('calfRaises') && CALF_RAISE_REGEX.test(id)) moves.add('calfRaises');
  });
  return Array.from(moves);
};

export const generateStrengthLogic = (exercises, config = {}) => {
  if (!config?.includeStrength) return null;

  const patterns = exercises.map((e) => e.exercise.pattern);
  const equipment = config.equipment || {};
  const forbiddenTags = getForbiddenTags(config);

  let preferredKeys = ['strictPress', 'floorPress'];

  if (patterns.includes('Push') && patterns.includes('Pull')) {
    preferredKeys = ['benchPress', 'floorPress', 'invertedRow', 'tempoPushup'];
  } else if (patterns.includes('Squat') && patterns.includes('Core')) {
    preferredKeys = ['overheadSquat', 'gobletSquat', 'splitSquat', 'gluteBridge'];
  } else if (patterns.includes('Hinge') && patterns.includes('Pull')) {
    preferredKeys = ['powerClean', 'sumoDeadlift', 'invertedRow', 'gluteBridge'];
  } else if (patterns.includes('Squat') && !patterns.includes('Hinge')) {
    preferredKeys = ['deadlift', 'sumoDeadlift', 'gluteBridge', 'deadBugHold'];
  } else if (patterns.includes('Push')) {
    preferredKeys = ['backSquat', 'gobletSquat', 'splitSquat', 'gluteBridge'];
  } else if (patterns.includes('Pull')) {
    preferredKeys = ['frontSquat', 'gobletSquat', 'splitSquat', 'gluteBridge'];
  } else if (patterns.includes('Hinge')) {
    preferredKeys = ['pushPress', 'floorPress', 'tempoPushup', 'deadBugHold'];
  } else if (patterns.includes('Core')) {
    preferredKeys = ['romanianDeadlift', 'sumoDeadlift', 'gluteBridge', 'deadBugHold'];
  }

  for (const key of preferredKeys) {
    const candidate = STRENGTH_CANDIDATES[key];
    if (isStrengthCandidateValid(candidate, equipment, forbiddenTags)) {
      return toStrengthResult(candidate);
    }
  }

  for (const key of SAFE_FALLBACK_ORDER) {
    const candidate = STRENGTH_CANDIDATES[key];
    if (isStrengthCandidateValid(candidate, equipment, forbiddenTags)) {
      return toStrengthResult(candidate);
    }
  }

  return toStrengthResult(STRENGTH_CANDIDATES.deadBugHold);
};
