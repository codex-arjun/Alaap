/** @type {import('tailwindcss').Config} */
export default {
  content: ['./index.html', './src/**/*.{ts,tsx}'],
  theme: {
    extend: {
      colors: {
        brand: {
          50: '#ecfdf8',
          100: '#d1faec',
          400: '#2dd4bf',
          500: '#14b8a6',
          600: '#0d9488',
          700: '#0f766e',
        },
        surface: {
          950: '#070b14',
          900: '#0f172a',
          850: '#131d33',
          800: '#1e293b',
          700: '#334155',
        },
      },
    },
  },
  plugins: [],
};
