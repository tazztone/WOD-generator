import { useEffect, useRef } from 'react';
import { useSettings } from '../context/SettingsContext';
import { useWorkout } from '../context/WorkoutContext';

export const useCapacitorBackButton = () => {
  const { modalOpen, setModalOpen } = useSettings();
  const { appState, setAppState } = useWorkout();
  const modalOpenRef = useRef(false);
  const appStateRef = useRef(appState);

  useEffect(() => {
    modalOpenRef.current = modalOpen;
  }, [modalOpen]);

  useEffect(() => {
    appStateRef.current = appState;
  }, [appState]);

  const backButtonLastPressRef = useRef(0);

  // Capacitor Back Button Logic
  useEffect(() => {
    let isMounted = true;
    let backButtonListener = null;

    const setupBackButton = async () => {
      try {
        const { App } = await import('@capacitor/app');
        const { Toast } = await import('@capacitor/toast');

        const listener = await App.addListener('backButton', () => {
          if (modalOpenRef.current) {
            setModalOpen(false);
            return;
          }

          switch (appStateRef.current) {
            case 'preview':
            case 'history':
            case 'calculator':
              setAppState('config');
              break;
            case 'active':
              setModalOpen(true);
              break;
            case 'config':
            default: {
              const now = Date.now();
              if (now - backButtonLastPressRef.current < 2000) {
                App.exitApp();
              } else {
                backButtonLastPressRef.current = now;
                Toast.show({ text: 'Tap back again to exit', duration: 'short' });
              }
              break;
            }
          }
        });

        if (!isMounted) {
          listener.remove();
        } else {
          backButtonListener = listener;
        }
      } catch {
        // Not running in Capacitor
      }
    };

    setupBackButton();

    return () => {
      isMounted = false;
      if (backButtonListener) {
        backButtonListener.remove();
      }
    };
  }, [setAppState, setModalOpen]);
};
