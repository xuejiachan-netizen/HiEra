import { defineConfig, presetUno } from 'unocss';
export default defineConfig({
    presets: [presetUno()],
    shortcuts: {
        'page-title': 'text-xl font-600 m-0',
        'section-card': 'bg-white rounded-lg p-4 shadow-sm',
    },
});
