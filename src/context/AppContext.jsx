import { useMemo } from 'react';
import { useCapacitorBackButton } from '../hooks/useCapacitorBackButton';
import { SettingsProvider, useSettings } from './SettingsContext';
import { WorkoutProvider, useWorkout } from './WorkoutContext';

export const AppProvider = ({ children }) => {
  return (
    <SettingsProvider>
      <WorkoutProvider>
        <AppInnerProvider>{children}</AppInnerProvider>
      </WorkoutProvider>
    </SettingsProvider>
  );
};

/**
 * Handles side effects that need both contexts (like back button)
 */
const AppInnerProvider = ({ children }) => {
  useCapacitorBackButton();

  return children;
};

// eslint-disable-next-line react-refresh/only-export-components
export const useAppContext = () => {
  const settings = useSettings();
  const workout = useWorkout();

  // Memoized so consumers don't re-render on every provider render —
  // only when a field they actually read changes identity.
  const state = useMemo(
    () => ({
      appState: workout.appState,
      lang: settings.lang,
      unit: settings.unit,
      config: settings.config,
      workout: workout.workout,
      history: workout.history,
      savedWorkouts: workout.savedWorkouts,
      saveError: workout.saveError,
      tooltip: settings.tooltip,
      modalOpen: settings.modalOpen,
    }),
    [
      workout.appState,
      settings.lang,
      settings.unit,
      settings.config,
      workout.workout,
      workout.history,
      workout.savedWorkouts,
      workout.saveError,
      settings.tooltip,
      settings.modalOpen,
    ]
  );

  const actions = useMemo(
    () => ({
      setAppState: workout.setAppState,
      setLang: settings.setLang,
      toggleLang: settings.toggleLang,
      toggleUnit: settings.toggleUnit,
      setConfig: settings.setConfig,
      setWorkout: workout.setWorkout,
      setModalOpen: settings.setModalOpen,
      generateWorkout: workout.generateWorkout,
      clearWorkout: workout.clearWorkout,
      swapExercise: workout.swapExercise,
      saveToHistory: workout.saveToHistory,
      deleteHistoryEntry: workout.deleteHistoryEntry,
      clearHistory: workout.clearHistory,
      toggleSaveWorkout: workout.toggleSaveWorkout,
      clearSaveError: workout.clearSaveError,
      handleTooltip: settings.handleTooltip,
      clearTooltip: settings.clearTooltip,
    }),
    // Setters from useState are stable; handlers are re-created per render by
    // the providers, so actions intentionally track the provider objects.
    [settings, workout]
  );

  return useMemo(() => ({ state, actions }), [state, actions]);
};
