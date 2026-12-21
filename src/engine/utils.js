// src/engine/utils.js
import { INJURY_MAP } from '../data/exercises.js';

export const getExerciseName = (ex, lang) => {
  if (!ex) return '';
  return lang === 'de' && ex.name_de ? ex.name_de : ex.name;
};

// Cache for forbidden tags sets based on the "avoid" array content
// This prevents repeated Set instantiation even if config objects are recreated or frozen
const forbiddenTagsCache = new Map();

export const isExerciseValid = (ex, currentConfig) => {
  if (!ex || !currentConfig) return false;
  const equipment = currentConfig.equipment || {};

  if (ex.equipment === 'Barbell' && !equipment.barbell) return false;
  if (ex.equipment === 'Dumbbell' && !equipment.dumbbell) return false;
  if (ex.equipment === 'Kettlebell' && !equipment.kettlebell) return false;
  if (ex.equipment === 'PullupBar' && !equipment.pullupBar) return false;
  if (ex.equipment === 'Rings' && !equipment.rings) return false;
  if (ex.equipment === 'Box' && !equipment.box) return false;
  if (ex.equipment === 'JumpRope' && !equipment.jumpRope) return false;
  if (ex.equipment === 'Machine' && !equipment.machine) return false;

  if (currentConfig.difficulty === 'Beginner') {
    if (ex.intensity === 'VeryHigh') return false;
  }

  if (currentConfig.forbiddenTagsSet instanceof Set && ex.tags) {
    if (ex.tags.some((tag) => currentConfig.forbiddenTagsSet.has(tag))) return false;
  } else if (currentConfig.avoid && currentConfig.avoid.length > 0) {
    const cacheKey = [...currentConfig.avoid].sort().join(',');
    let forbiddenTagsSet = forbiddenTagsCache.get(cacheKey);

    if (!forbiddenTagsSet) {
      forbiddenTagsSet = new Set();
      for (const area of currentConfig.avoid) {
        const forbiddenTags = INJURY_MAP[area];
        if (forbiddenTags) {
          for (let i = 0; i < forbiddenTags.length; i++) {
            forbiddenTagsSet.add(forbiddenTags[i]);
          }
        }
      }
      forbiddenTagsCache.set(cacheKey, forbiddenTagsSet);
    }
    if (ex.tags && ex.tags.some((tag) => forbiddenTagsSet.has(tag))) return false;
  }

  return true;
};
