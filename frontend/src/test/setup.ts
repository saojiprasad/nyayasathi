import '@testing-library/jest-dom/vitest';
import { vi } from 'vitest';

Object.defineProperty(window, 'scrollTo', { value: vi.fn(), writable: true });
Object.defineProperty(window.navigator, 'onLine', { value: true, configurable: true });

vi.mock('virtual:pwa-register', () => ({ registerSW: () => vi.fn().mockResolvedValue(undefined) }));
