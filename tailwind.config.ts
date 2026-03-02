import type { Config } from 'tailwindcss';

export default {
  content: ['./src/**/*.{html,js,svelte,ts}'],
  darkMode: 'class',
  theme: {
    extend: {
      colors: {
        "primary": "#FF2A6D", // Neon Pink from PRD / Design Ref
        "secondary": "#05D9E8", // Neon Cyan from PRD / Design Ref
        "warning": "#D1F700", // Neon Yellow from PRD / Design Ref

        // Mapping aliases for consistency across screens
        "neon-pink": "#FF2A6D",
        "neon-cyan": "#05D9E8",
        "neon-yellow": "#D1F700",

        "background-light": "#f8f5f6",
        "background-dark": "#0F0F13", // Void Black
        "void": "#0F0F13",    // Void Black Alias

        "surface-dark": "#1A1A24", // Asphalt
        "panel": "#1A1A24",   // Asphalt Alias
        "panel-dark": "#1A1A24", // Asphalt Alias

        "text-main": "#F0F6F0", // Phosphor White
        "text-phosphor": "#F0F6F0", // Phosphor White Alias
        "phosphor": "#F0F6F0", // Phosphor White Alias

        "text-muted": "#6D7278", // Steel
        "steel": "#6D7278",   // Steel Alias

        "success": "#00FF94", // System Go
      },
      fontFamily: {
        "display": ["Space Grotesk", "sans-serif"], // Main display font
        "body": ["Space Grotesk", "sans-serif"],    // Main body font
        "mono": ["JetBrains Mono", "monospace"],    // Code/Data font
        "alt": ["Chakra Petch", "sans-serif"],      // Alternate display font
      },
      boxShadow: {
        "neon-pink": "0 0 10px rgba(255, 42, 109, 0.5), 0 0 20px rgba(255, 42, 109, 0.3)",
        "neon-cyan": "0 0 8px rgba(5, 217, 232, 0.4)",
        "neon-yellow": "0 0 8px rgba(209, 247, 0, 0.4)",
        "glow-pink": "0 0 10px rgba(255, 42, 109, 0.5)",
        "glow-cyan": "0 0 10px rgba(5, 217, 232, 0.5)",
      },
      backgroundImage: {
        'scanlines': 'linear-gradient(rgba(18, 16, 16, 0) 50%, rgba(0, 0, 0, 0.25) 50%), linear-gradient(90deg, rgba(255, 0, 0, 0.06), rgba(0, 255, 0, 0.02), rgba(0, 0, 255, 0.06))',
        'gradient-card': 'linear-gradient(to top, #0F0F13 0%, rgba(15, 15, 19, 0.9) 20%, rgba(15, 15, 19, 0) 60%)',
        'grid-pattern': "linear-gradient(to right, #1A1A24 1px, transparent 1px), linear-gradient(to bottom, #1A1A24 1px, transparent 1px)",
      },
      animation: {
        'pulse-fast': 'pulse 1.5s cubic-bezier(0.4, 0, 0.6, 1) infinite',
        'glitch-short': 'glitch-anim 0.3s cubic-bezier(.25, .46, .45, .94) both',
        'shimmer': 'shimmer 1s infinite',
      },
      keyframes: {
        shimmer: {
            '100%': { transform: 'translateX(100%)' },
        },
        'glitch-anim': {
            '0%': { transform: 'translate(0)' },
            '20%': { transform: 'translate(-2px, 2px)' },
            '40%': { transform: 'translate(-2px, -2px)' },
            '60%': { transform: 'translate(2px, 2px)' },
            '80%': { transform: 'translate(2px, -2px)' },
            '100%': { transform: 'translate(0)' },
        }
      }
    },
  },
  plugins: [],
} satisfies Config;
