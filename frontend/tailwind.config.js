/** @type {import('tailwindcss').Config} */
export default {
  content: ['./index.html', './src/**/*.{js,ts,jsx,tsx}'],
  theme: {
    extend: {
      colors: {
        ink: '#17211f',
        forest: { 50: '#eef6f3', 100: '#d8ebe4', 600: '#176b5b', 700: '#14584c', 800: '#143c36', 900: '#102e2a' },
        saffron: { 50: '#fff8e8', 100: '#feefc4', 400: '#eab54c', 500: '#d99b29', 600: '#b87916' },
        sand: { 50: '#fbfaf7', 100: '#f7f5ef', 200: '#ece8dd', 300: '#ddd6c7' }
      },
      boxShadow: { card: '0 10px 30px rgba(18, 47, 42, 0.07)' },
      fontFamily: { sans: ['Inter', 'Noto Sans', 'Noto Sans Devanagari', 'system-ui', 'sans-serif'], serif: ['Georgia', 'Noto Serif', 'serif'] }
    }
  },
  plugins: []
};
