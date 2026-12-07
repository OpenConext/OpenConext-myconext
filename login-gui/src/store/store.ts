import { create } from 'zustand';
import { persist } from 'zustand/middleware';

import { isSystemDarkMode } from '@myconext/shared-gui';

type AppStoreState = {
    dark: boolean;
    toggleDark: () => void;
};

export const useAppStore = create<AppStoreState>()(
    persist(
        (set) => ({
            dark: isSystemDarkMode(),
            toggleDark: () => set((state) => ({ dark: !state.dark })),
        }),
        {
            name: 'login-gui-app-store',
            partialize: (state) => ({ dark: state.dark }),
        },
    ),
);
