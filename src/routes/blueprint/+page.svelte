<script lang="ts">
    // Screen 3: Blueprint (Recipe Detail)
</script>

<div class="bg-background-dark text-phosphor font-display antialiased min-h-screen flex flex-col relative overflow-x-hidden selection:bg-primary selection:text-white pb-24">
    <!-- Top Navigation -->
    <header class="fixed top-0 left-0 right-0 z-50 bg-void/90 backdrop-blur-md border-b border-white/10 h-16 flex items-center px-4 justify-between">
        <a href="/drop" class="flex items-center gap-2 text-primary cursor-pointer active:opacity-70 transition-opacity">
            <span class="material-symbols-outlined text-2xl">arrow_back</span>
            <span class="text-sm font-bold tracking-widest text-steel uppercase">Abort</span>
        </a>
        <div class="text-center">
            <h1 class="text-xs tracking-[0.2em] text-cyan font-bold">BLUEPRINT v.2.0</h1>
        </div>
        <div class="flex items-center gap-4">
            <span class="material-symbols-outlined text-steel hover:text-white cursor-pointer transition-colors">share</span>
            <span class="material-symbols-outlined text-steel hover:text-white cursor-pointer transition-colors">favorite</span>
        </div>
    </header>

    <!-- Main Content Wrapper -->
    <main class="flex-1 w-full max-w-md mx-auto mt-16 relative">
        <!-- Hero Section with Glitch Effect -->
        <div class="relative w-full aspect-[4/3] bg-panel overflow-hidden group">
            <div class="absolute inset-0 bg-cover bg-center z-0 transition-transform duration-700 group-hover:scale-105" style="background-image: url('https://lh3.googleusercontent.com/aida-public/AB6AXuA3SMthuwaC2AesBpmkZBe4SBR0IUHgcZr3NvEmRkq-e3YJDxVjQv8wiLp_1yIFproyUAfBrk_ibYRhTyqSeRhtz-a7aAerDsW7g_FW0GJZPYbR6SyNXKk14nLoW2nun0tdSetKxqarro-wBP2pFyx8RqGcWx-clO8v73aLW4ZwIltB9pYQEiwIEO-6h_vMZ8W3OodQ2-nQBn9fpqbyFdFxaWeT4Et6xf2RCErYhcpELnh5ocIEPyVUAvsxVxPh4HZKQOdUxTdGzuM2');">
            </div>
            <!-- Scanline Overlay -->
            <div class="scanlines"></div>
            <!-- Gradient Overlay -->
            <div class="absolute inset-0 bg-gradient-to-t from-void via-void/50 to-transparent z-10"></div>

            <!-- Title Block -->
            <div class="absolute bottom-0 left-0 w-full p-5 z-20">
                <div class="flex items-center gap-2 mb-2">
                    <span class="bg-cyan/10 text-cyan border border-cyan/30 text-[10px] px-2 py-0.5 rounded font-bold tracking-wider uppercase backdrop-blur-sm">
                        Class A
                    </span>
                    <span class="bg-primary/10 text-primary border border-primary/30 text-[10px] px-2 py-0.5 rounded font-bold tracking-wider uppercase backdrop-blur-sm flex items-center gap-1">
                        <span class="material-symbols-outlined text-[10px]">local_fire_department</span> Hot
                    </span>
                </div>
                <h1 class="text-4xl font-bold leading-[0.9] text-white uppercase tracking-tighter glitch-text mb-1" data-text="TURBO KIMCHI UDON">
                    TURBO KIMCHI UDON
                </h1>
                <p class="text-steel text-sm font-mono tracking-tight mt-1">ENGINEERING TIME: 12 MINS</p>
            </div>
        </div>

        <!-- Mission Control Panel -->
        <div class="px-5 py-6 space-y-8">
            <!-- Specs Grid -->
            <section aria-label="Mission Specs">
                <div class="flex items-center justify-between mb-3">
                    <h3 class="text-xs font-bold text-steel uppercase tracking-[0.15em] flex items-center gap-2">
                        <span class="w-1.5 h-1.5 bg-cyan rounded-full animate-pulse-fast"></span>
                        Mission Specs
                    </h3>
                    <div class="bg-panel rounded p-0.5 flex border border-white/10">
                        <button class="px-3 py-1 rounded-[1px] text-xs font-bold bg-white/10 text-white shadow-sm transition-all">1x</button>
                        <button class="px-3 py-1 rounded-[1px] text-xs font-bold text-steel hover:text-white transition-all">2x</button>
                    </div>
                </div>
                <div class="grid grid-cols-2 gap-3">
                    <!-- Stat Card 1 -->
                    <div class="bg-panel border border-white/5 rounded p-3 relative overflow-hidden group">
                        <div class="absolute top-0 right-0 p-1 opacity-20">
                            <span class="material-symbols-outlined text-4xl">bolt</span>
                        </div>
                        <p class="text-steel text-[10px] uppercase tracking-widest mb-1">Energy</p>
                        <p class="text-2xl font-bold text-white font-mono">520<span class="text-sm text-steel ml-1">kcal</span></p>
                    </div>
                    <!-- Stat Card 2 -->
                    <div class="bg-panel border border-white/5 rounded p-3 relative overflow-hidden group">
                        <div class="absolute top-0 right-0 p-1 opacity-20">
                            <span class="material-symbols-outlined text-4xl">fitness_center</span>
                        </div>
                        <p class="text-steel text-[10px] uppercase tracking-widest mb-1">Protein</p>
                        <p class="text-2xl font-bold text-white font-mono">24<span class="text-sm text-steel ml-1">g</span></p>
                    </div>
                    <!-- Stat Card 3 -->
                    <div class="bg-panel border border-white/5 rounded p-3 relative overflow-hidden group">
                        <div class="absolute top-0 right-0 p-1 opacity-20">
                            <span class="material-symbols-outlined text-4xl">cleaning_services</span>
                        </div>
                        <p class="text-steel text-[10px] uppercase tracking-widest mb-1">Cleanup</p>
                        <div class="flex items-center gap-1 text-success font-bold font-mono text-lg">
                            <span class="material-symbols-outlined text-sm">check_circle</span>
                            MINIMAL
                        </div>
                    </div>
                    <!-- Stat Card 4 -->
                    <div class="bg-panel border border-cyan/30 rounded p-3 relative overflow-hidden group shadow-[0_0_10px_rgba(5,217,232,0.1)]">
                        <div class="absolute top-0 right-0 p-1 opacity-20 text-cyan">
                            <span class="material-symbols-outlined text-4xl">microwave</span>
                        </div>
                        <p class="text-cyan text-[10px] uppercase tracking-widest mb-1">Gear Reqd</p>
                        <p class="text-lg font-bold text-white font-mono leading-tight">AIR FRYER<br/>+ PAN</p>
                    </div>
                </div>
            </section>

            <!-- Texture Upgrade (Callout) -->
            <section class="relative bg-panel border border-yellow rounded p-4 overflow-hidden">
                <div class="absolute top-0 right-0 bg-yellow text-void text-[9px] font-bold px-1.5 py-0.5 uppercase tracking-wider">
                    Optimization Tip
                </div>
                <div class="flex gap-4 items-start">
                    <div class="shrink-0 text-yellow mt-1">
                        <span class="material-symbols-outlined text-3xl">warning</span>
                    </div>
                    <div>
                        <h4 class="text-yellow font-bold uppercase tracking-wide text-sm mb-1">Texture Upgrade</h4>
                        <p class="text-phosphor text-sm leading-relaxed opacity-90">
                            <span class="font-bold text-white">CRUNCH FACTOR CRITICAL.</span> Crush Doritos or Fried Garlic on top before serving. Increases mouthfeel by 40%.
                        </p>
                    </div>
                </div>
            </section>

            <!-- The Loadout -->
            <section aria-label="Ingredient Loadout">
                <div class="flex items-center justify-between mb-4 border-b border-white/10 pb-2">
                    <h3 class="text-xs font-bold text-steel uppercase tracking-[0.15em]">System Loadout</h3>
                    <span class="text-[10px] font-mono text-success">STATUS: 80% READY</span>
                </div>
                <ul class="space-y-3">
                    <!-- Available Item -->
                    <li class="group flex items-center justify-between p-2 hover:bg-white/5 rounded transition-colors cursor-default">
                        <div class="flex items-center gap-3">
                            <div class="w-5 h-5 rounded-full border border-steel flex items-center justify-center group-hover:border-success group-hover:bg-success/10 transition-colors">
                                <span class="material-symbols-outlined text-sm text-transparent group-hover:text-success">check</span>
                            </div>
                            <span class="text-phosphor font-mono text-sm">1 pack Udon (Frozen)</span>
                        </div>
                        <span class="text-steel text-xs font-mono">STASH</span>
                    </li>
                    <!-- Available Item -->
                    <li class="group flex items-center justify-between p-2 hover:bg-white/5 rounded transition-colors cursor-default">
                        <div class="flex items-center gap-3">
                            <div class="w-5 h-5 rounded-full border border-steel flex items-center justify-center group-hover:border-success group-hover:bg-success/10 transition-colors">
                                <span class="material-symbols-outlined text-sm text-transparent group-hover:text-success">check</span>
                            </div>
                            <span class="text-phosphor font-mono text-sm">2 tbsp Kimchi</span>
                        </div>
                        <span class="text-steel text-xs font-mono">STASH</span>
                    </li>
                    <!-- Available Item -->
                    <li class="group flex items-center justify-between p-2 hover:bg-white/5 rounded transition-colors cursor-default">
                        <div class="flex items-center gap-3">
                            <div class="w-5 h-5 rounded-full border border-steel flex items-center justify-center group-hover:border-success group-hover:bg-success/10 transition-colors">
                                <span class="material-symbols-outlined text-sm text-transparent group-hover:text-success">check</span>
                            </div>
                            <span class="text-phosphor font-mono text-sm">1 Egg (Large)</span>
                        </div>
                        <span class="text-steel text-xs font-mono">STASH</span>
                    </li>
                    <!-- Missing Item (Critical) -->
                    <li class="relative group flex items-start justify-between p-3 bg-primary/5 border border-primary/30 rounded cursor-pointer hover:bg-primary/10 transition-colors">
                        <div class="flex gap-3">
                            <div class="mt-0.5">
                                <span class="material-symbols-outlined text-primary text-lg animate-pulse">error</span>
                            </div>
                            <div>
                                <span class="text-primary font-bold font-mono text-sm block tracking-wide">MISSING: SCALLIONS</span>
                                <div class="flex items-center gap-1 mt-1 text-xs text-primary/80">
                                    <span class="material-symbols-outlined text-[10px]">near_me</span>
                                    <span>H-Mart (0.4mi)</span>
                                </div>
                            </div>
                        </div>
                        <button class="bg-primary text-white text-[10px] font-bold px-2 py-1 rounded hover:bg-primary/80 transition-colors uppercase tracking-wider">
                            Acquire
                        </button>
                    </li>
                    <!-- Missing Item (Critical) -->
                    <li class="relative group flex items-start justify-between p-3 bg-primary/5 border border-primary/30 rounded cursor-pointer hover:bg-primary/10 transition-colors">
                        <div class="flex gap-3">
                            <div class="mt-0.5">
                                <span class="material-symbols-outlined text-primary text-lg animate-pulse">error</span>
                            </div>
                            <div>
                                <span class="text-primary font-bold font-mono text-sm block tracking-wide">MISSING: SESAME OIL</span>
                                <div class="flex items-center gap-1 mt-1 text-xs text-primary/80">
                                    <span class="material-symbols-outlined text-[10px]">near_me</span>
                                    <span>Target (0.8mi)</span>
                                </div>
                            </div>
                        </div>
                        <button class="bg-primary text-white text-[10px] font-bold px-2 py-1 rounded hover:bg-primary/80 transition-colors uppercase tracking-wider">
                            Acquire
                        </button>
                    </li>
                </ul>
            </section>
            <!-- Bottom Spacer -->
            <div class="h-8"></div>
        </div>
    </main>

    <!-- Sticky Footer -->
    <footer class="fixed bottom-0 left-0 right-0 p-4 bg-void/80 backdrop-blur-lg border-t border-white/10 z-40">
        <div class="max-w-md mx-auto">
            <a href="/kitchen" class="group w-full relative bg-primary hover:bg-primary/90 text-white font-display font-bold text-lg py-4 rounded shadow-neon-pink transition-all overflow-hidden flex items-center justify-center">
                <!-- Button Glitch Lines -->
                <div class="absolute inset-0 w-full h-full opacity-0 group-hover:opacity-20 transition-opacity bg-[url('data:image/svg+xml;base64,PHN2ZyB4bWxucz0iaHR0cDovL3d3dy53My5vcmcvMjAwMC9zdmciIHdpZHRoPSI0IiBoZWlnaHQ9IjQiPgo8cmVjdCB3aWR0aD0iNCIgaGVpZ2h0PSI0IiBmaWxsPSIjZmZmIiAvPgo8L3N2Zz4=')]"></div>
                <span class="relative z-10 flex items-center justify-center gap-2 tracking-widest uppercase">
                    <span class="material-symbols-outlined animate-pulse">play_circle</span>
                    Initiate Sequence
                </span>
            </a>
        </div>
    </footer>
</div>
