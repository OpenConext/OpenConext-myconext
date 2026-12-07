import { create } from 'zustand';
import { persist } from 'zustand/middleware';

import { isSystemDarkMode } from '@myconext/shared-gui';

type AppStoreState = {
    dark: boolean;
    toggleDark: () => void;
    introHidden: boolean;
    hideIntro: () => void;
};

export const useAppStore = create<AppStoreState>()(
    persist(
        (set) => ({
            dark: isSystemDarkMode(),
            toggleDark: () => set((state) => ({ dark: !state.dark })),
            introHidden: false,
            hideIntro: () => set({ introHidden: true }),
        }),
        {
            name: 'my-gui',
            // only the theme and the dismissed intro alert are remembered in localStorage
            partialize: (state) => ({
                dark: state.dark,
                introHidden: state.introHidden,
            }),
        },
    ),
);
