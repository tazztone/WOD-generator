export const getSecureRandom = () => {
  const array = new Uint32Array(1);
  crypto.getRandomValues(array);
  return array[0] / (0xffffffff + 1);
};

export const getSecureId = (prefix = 'wod') => {
  try {
    if (crypto && typeof crypto.randomUUID === 'function') {
      return `${prefix}-${crypto.randomUUID()}`;
    }
  } catch {
    // Fall through to insecure-context fallback below
  }
  const rand = Math.floor(getSecureRandom() * 0xffffffff).toString(36);
  return `${prefix}-${Date.now().toString(36)}-${rand}`;
};
