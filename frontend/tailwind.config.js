/** @type {import('tailwindcss').Config} */
export default {
  content: ['./index.html', './src/**/*.{js,jsx}'],
  theme: {
    extend: {
      colors: {
        paper: '#F7F7F4',
        ink: '#14181F',
        'ink-soft': '#4B5160',
        line: '#DDDFD6',
        ledger: '#0F7A5C',
        'ledger-soft': '#E4F2ED',
        debit: '#B23A2E',
        'debit-soft': '#FBEAE8',
        navy: '#16233D',
        'navy-soft': '#EDF0F5',
      },
      fontFamily: {
        sans: ['"IBM Plex Sans"', 'system-ui', 'sans-serif'],
        mono: ['"IBM Plex Mono"', 'ui-monospace', 'monospace'],
      },
    },
  },
  plugins: [],
}
