<script lang="ts">
    // Screen 2: The Drop (Recipe Selection)
</script>

<div class="h-screen flex flex-col overflow-hidden relative w-full max-w-md mx-auto bg-background-dark border-x border-surface-dark shadow-2xl">
    <!-- Header -->
    <header class="flex-none px-4 pt-6 pb-2 z-10">
        <div class="flex items-center justify-between mb-2">
            <div class="flex items-center gap-2 text-primary">
                <span class="material-symbols-outlined text-lg animate-pulse">terminal</span>
                <span class="font-mono text-xs tracking-widest">SYSTEM_READY</span>
            </div>
            <div class="flex gap-1">
                <div class="h-1 w-1 bg-secondary rounded-full"></div>
                <div class="h-1 w-1 bg-secondary rounded-full opacity-50"></div>
                <div class="h-1 w-1 bg-secondary rounded-full opacity-25"></div>
            </div>
        </div>
        <div class="flex items-center justify-between border-b border-surface-dark pb-4">
            <h1 class="font-display font-bold text-xl tracking-wide flex-1 text-center" data-text="POSSIBLE OUTCOMES: 3">
                POSSIBLE OUTCOMES: <span class="text-secondary">3</span>
            </h1>
            <div class="absolute right-4 top-14 flex items-center justify-center w-8 h-8 rounded border border-surface-dark text-text-muted">
                <span class="material-symbols-outlined text-sm">tune</span>
            </div>
        </div>
    </header>

    <!-- Main Content: Card Stack -->
    <main class="flex-1 relative w-full max-w-md mx-auto flex flex-col justify-center items-center px-4 perspective-1000">
        <!-- Background Card (Hint of next item) -->
        <div class="absolute top-[6%] w-[90%] h-[80%] bg-surface-dark rounded-xl border border-white/5 opacity-40 scale-95 translate-y-4 z-0"></div>
        <div class="absolute top-[4%] w-[95%] h-[82%] bg-surface-dark rounded-xl border border-white/10 opacity-60 scale-[0.98] translate-y-2 z-10"></div>

        <!-- Active Card -->
        <div class="relative w-full h-[85%] bg-surface-dark rounded-xl border border-primary/50 shadow-neon-pink overflow-hidden clip-corner z-20 group">
            <!-- Image Background -->
            <div class="absolute inset-0 bg-cover bg-center" style="background-image: url('https://lh3.googleusercontent.com/aida-public/AB6AXuBKM2gFReCt5olXB1kJU2bGqqUTGYAQbcbTwjW1OGVWHV3-DlZLpgNq3YlMUDt3r1nC5LGxyqVPVKyj9uaaeYmZUIT86LR5fin5Yk8r33famYxejLiMgp38-tY9hZV20AKLqIFKskG0N1HWA8H602fOlMCAR1ZP1Cl1YWKmDS0WzpzqYfKq7mltLPn5N7SZt_hAk7et609WlFv6YnXKE6KBHadieWTSI8QtS9a1waMtTgQ0IOqAZw67xQgqNvZgeS89qXbcH2S_DZBC');">
                <div class="absolute inset-0 bg-gradient-card"></div>
            </div>

            <!-- Top Tags -->
            <div class="absolute top-4 left-4 right-4 flex justify-between items-start">
                <div class="bg-surface-dark/90 backdrop-blur px-3 py-1 rounded border border-secondary/30 text-secondary font-mono text-xs font-bold tracking-wider">
                    MATCH: 98%
                </div>
                <div class="bg-primary/20 backdrop-blur p-2 rounded-full border border-primary/50 text-primary">
                    <span class="material-symbols-outlined text-xl">local_fire_department</span>
                </div>
            </div>

            <!-- Content Overlay -->
            <div class="absolute bottom-0 left-0 right-0 p-5 flex flex-col gap-4">
                <!-- Title & Badge -->
                <div>
                    <h2 class="font-display font-black text-3xl uppercase leading-none mb-2 tracking-tight text-white drop-shadow-lg">
                        Turbo Kimchi <br/> Udon
                    </h2>
                    <div class="flex items-center gap-2 text-text-muted text-xs font-mono">
                        <span class="material-symbols-outlined text-sm">engineering</span>
                        <span>ENGINEERED FROM STASH</span>
                    </div>
                </div>

                <!-- Stats Grid (HUD) -->
                <div class="grid grid-cols-3 gap-2">
                    <div class="bg-surface-dark/70 backdrop-blur border border-white/10 p-2 rounded flex flex-col items-center justify-center gap-1">
                        <span class="text-text-muted text-[10px] font-mono uppercase">Time</span>
                        <div class="flex items-center gap-1 text-secondary font-bold">
                            <span class="material-symbols-outlined text-sm">schedule</span>
                            <span>12m</span>
                        </div>
                    </div>
                    <div class="bg-surface-dark/70 backdrop-blur border border-white/10 p-2 rounded flex flex-col items-center justify-center gap-1">
                        <span class="text-text-muted text-[10px] font-mono uppercase">Dishes</span>
                        <div class="flex items-center gap-1 text-secondary font-bold">
                            <span class="material-symbols-outlined text-sm">soup_kitchen</span>
                            <span>1</span>
                        </div>
                    </div>
                    <div class="bg-surface-dark/70 backdrop-blur border border-white/10 p-2 rounded flex flex-col items-center justify-center gap-1">
                        <span class="text-text-muted text-[10px] font-mono uppercase">Cost</span>
                        <div class="flex items-center gap-1 text-secondary font-bold">
                            <span class="material-symbols-outlined text-sm">attach_money</span>
                            <span>0</span>
                        </div>
                    </div>
                </div>

                <!-- Smart Expansion -->
                <div class="relative mt-1">
                    <div class="absolute -top-3 left-3 bg-background-dark px-2 text-[10px] font-mono text-warning border border-warning/30 rounded z-10">
                        SMART EXPANSION DETECTED
                    </div>
                    <div class="border border-warning/40 bg-warning/5 rounded p-3 flex items-center justify-between gap-3">
                        <div class="flex items-center gap-3">
                            <div class="w-10 h-10 rounded bg-surface-dark border border-white/10 flex items-center justify-center overflow-hidden">
                                <span class="material-symbols-outlined text-warning">ac_unit</span>
                            </div>
                            <div class="flex flex-col">
                                <span class="text-sm font-bold text-white leading-tight">Add Frozen Gyoza?</span>
                                <span class="text-xs text-text-muted font-mono">+3 mins cook time</span>
                            </div>
                        </div>
                        <button class="h-8 w-8 rounded flex items-center justify-center border border-warning/50 text-warning hover:bg-warning/20 transition-colors">
                            <span class="material-symbols-outlined text-lg">add</span>
                        </button>
                    </div>
                </div>

                <!-- Cleanup Report -->
                <div class="flex items-center justify-between border-t border-white/10 pt-3">
                    <div class="flex items-center gap-2 text-xs text-text-muted">
                        <span class="material-symbols-outlined text-sm text-secondary">cleaning_services</span>
                        <span class="font-mono">CLEANUP: 1 BOWL, 1 CHOPSTICK</span>
                    </div>
                </div>
            </div>

            <!-- Scanline on active card specifically -->
            <div class="absolute inset-0 pointer-events-none bg-[length:100%_4px,6px_100%] bg-[linear-gradient(rgba(18,16,16,0)_50%,rgba(0,0,0,0.1)_50%),linear-gradient(90deg,rgba(255,0,0,0.03),rgba(0,255,0,0.01),rgba(0,0,255,0.03))]"></div>
        </div>
    </main>

    <!-- Bottom Actions -->
    <div class="flex-none px-6 pb-6 pt-4 w-full max-w-md mx-auto">
        <div class="flex items-center justify-center gap-6">
            <!-- Reject Button -->
            <button class="group flex flex-col items-center gap-2">
                <div class="h-16 w-16 rounded-full border-2 border-surface-dark bg-background-dark flex items-center justify-center text-text-muted transition-all duration-200 group-hover:border-red-500 group-hover:text-red-500 group-hover:shadow-[0_0_15px_rgba(239,68,68,0.4)]">
                    <span class="material-symbols-outlined text-3xl">close</span>
                </div>
                <span class="text-xs font-mono text-text-muted tracking-widest group-hover:text-white">REJECT</span>
            </button>

            <!-- Lock In Button -->
            <a href="/blueprint" class="group flex flex-col items-center gap-2">
                <div class="h-20 w-20 rounded-2xl bg-primary text-background-dark flex items-center justify-center shadow-neon-pink transition-transform duration-200 hover:scale-105 active:scale-95">
                    <span class="material-symbols-outlined text-4xl font-bold">check</span>
                </div>
                <span class="text-xs font-mono font-bold text-primary tracking-widest uppercase shadow-black drop-shadow-sm">INITIATE</span>
            </a>

            <!-- Save for Later Button -->
            <button class="group flex flex-col items-center gap-2">
                <div class="h-16 w-16 rounded-full border-2 border-surface-dark bg-background-dark flex items-center justify-center text-text-muted transition-all duration-200 group-hover:border-secondary group-hover:text-secondary group-hover:shadow-neon-cyan">
                    <span class="material-symbols-outlined text-3xl">bookmark</span>
                </div>
                <span class="text-xs font-mono text-text-muted tracking-widest group-hover:text-white">STASH</span>
            </button>
        </div>
    </div>

    <!-- Bottom Navigation Bar -->
    <div class="relative flex-none w-full bg-background-dark border-t border-surface-dark">
        <div class="flex gap-2 px-4 pb-4 pt-2">
            <a class="flex flex-1 flex-col items-center justify-end gap-1 text-text-muted hover:text-white transition-colors" href="/">
                <span class="material-symbols-outlined text-2xl">kitchen</span>
                <p class="text-[10px] font-mono font-medium tracking-wider">STASH</p>
            </a>
            <a class="flex flex-1 flex-col items-center justify-end gap-1 text-primary drop-shadow-[0_0_8px_rgba(255,42,109,0.8)]" href="/drop">
                <span class="material-symbols-outlined text-2xl" style="font-variation-settings: 'FILL' 1;">local_fire_department</span>
                <p class="text-[10px] font-mono font-medium tracking-wider">DROP</p>
            </a>
            <a class="flex flex-1 flex-col items-center justify-end gap-1 text-text-muted hover:text-white transition-colors" href="/blueprint">
                <span class="material-symbols-outlined text-2xl">assignment</span>
                <p class="text-[10px] font-mono font-medium tracking-wider">BLUEPRINT</p>
            </a>
            <a class="flex flex-1 flex-col items-center justify-end gap-1 text-text-muted hover:text-white transition-colors" href="/kitchen">
                <span class="material-symbols-outlined text-2xl">play_circle</span>
                <p class="text-[10px] font-mono font-medium tracking-wider">LIVE</p>
            </a>
            <a class="flex flex-1 flex-col items-center justify-end gap-1 text-text-muted hover:text-white transition-colors" href="/debrief">
                <span class="material-symbols-outlined text-2xl">insights</span>
                <p class="text-[10px] font-mono font-medium tracking-wider">Debrief</p>
            </a>
        </div>
    </div>
</div>
