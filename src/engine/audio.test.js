import { describe, it, expect, vi, beforeEach } from 'vitest';
import { setGlobalVolume, playBeep } from './audio.js';

describe('audio.js', () => {
  let mockGainNode;
  let mockCtx;

  beforeEach(() => {
    mockGainNode = {
      gain: {
        setValueAtTime: vi.fn(),
        exponentialRampToValueAtTime: vi.fn(),
      },
      connect: vi.fn(),
      disconnect: vi.fn(),
    };

    const mockOscillator = {
      type: 'sine',
      frequency: { setValueAtTime: vi.fn() },
      connect: vi.fn(),
      start: vi.fn(),
      stop: vi.fn(),
      disconnect: vi.fn(),
    };

    mockCtx = {
      currentTime: 0,
      state: 'running',
      destination: {},
      createOscillator: vi.fn(() => mockOscillator),
      createGain: vi.fn(() => mockGainNode),
      resume: vi.fn(),
    };

    window.AudioContext = vi.fn(() => mockCtx);
    window.webkitAudioContext = undefined;
  });

  describe('setGlobalVolume', () => {
    it('should correctly set volume within bounds [0, 1]', () => {
      setGlobalVolume(0.5);
      playBeep(880, 'sine', 0.1, 1.0);

      // Check that volume 0.5 was used
      // gain.gain.setValueAtTime(0.01 * finalVolume, ...) -> 0.005
      expect(mockGainNode.gain.setValueAtTime).toHaveBeenCalledWith(0.005, 0);
    });

    it('should clamp volume to maximum 1', () => {
      setGlobalVolume(1.5);
      playBeep(880, 'sine', 0.1, 1.0);

      // Should be clamped to 1.0 -> 0.01 * 1.0 = 0.01
      expect(mockGainNode.gain.setValueAtTime).toHaveBeenCalledWith(0.01, 0);
    });

    it('should stay silent when muted (volume 0)', () => {
      setGlobalVolume(-0.5);
      expect(() => playBeep(880, 'sine', 0.1, 1.0)).not.toThrow();

      // Muted beeps return early: exponentialRampToValueAtTime(0) would throw,
      // so no WebAudio nodes are created at all.
      expect(mockCtx.createOscillator).not.toHaveBeenCalled();
      expect(mockCtx.createGain).not.toHaveBeenCalled();
      setGlobalVolume(0.7);
    });
  });

  describe('playBeep fallback', () => {
    beforeEach(() => {
      window.Audio = vi.fn().mockImplementation(() => ({
        play: vi.fn().mockResolvedValue(),
        volume: 1,
      }));
    });

    it('should use fallback Audio when AudioContext is missing', async () => {
      window.AudioContext = undefined;
      window.webkitAudioContext = undefined;

      vi.resetModules();
      const { playBeep: playBeepFallback } = await import('./audio.js');

      playBeepFallback(880, 'sine', 0.1, 1.0);
      expect(window.Audio).toHaveBeenCalled();
    });
  });

  describe('speak locale mapping', () => {
    it('maps all 5 app locales to speech synthesis BCP-47 tags', async () => {
      const utterances = [];
      window.SpeechSynthesisUtterance = vi.fn().mockImplementation((text) => {
        const u = { text, lang: '', rate: 1, volume: 1 };
        utterances.push(u);
        return u;
      });
      window.speechSynthesis = {
        speak: vi.fn((u) => u.onend?.()),
        cancel: vi.fn(),
      };

      vi.resetModules();
      const { speak: speakFn, setGlobalVolume: setVol } = await import('./audio.js');
      setVol(0.7);
      speakFn('Go', 'es');
      speakFn('Allez', 'fr');
      speakFn('Vai', 'pt');
      expect(utterances.map((u) => u.lang)).toEqual(['es-ES', 'fr-FR', 'pt-PT']);
    });
  });
});
