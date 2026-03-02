<script lang="ts">
    // Screen 5: Mission Debrief (Summary)
</script>

<div class="fixed inset-0 scanlines opacity-30 pointer-events-none z-50"></div>
<div class="fixed top-0 left-0 w-full h-1 bg-primary z-50 shadow-[0_0_15px_rgba(244,52,113,0.7)]"></div>

<div class="relative flex flex-col min-h-screen max-w-md mx-auto bg-background-light dark:bg-background-dark shadow-2xl overflow-hidden border-x border-panel-dark/50">
    <!-- Header -->
    <header class="flex items-center bg-background-dark p-4 pb-2 justify-between border-b border-panel-dark z-40 relative">
        <a href="/kitchen" aria-label="Back" class="text-text-phosphor flex size-12 shrink-0 items-center justify-center hover:text-primary transition-colors">
            <span class="material-symbols-outlined" style="font-size: 24px;">arrow_back</span>
        </a>
        <h2 class="text-text-phosphor text-lg font-bold leading-tight tracking-[0.1em] uppercase flex-1 text-center pr-12 text-glow">Mission Debrief</h2>
    </header>

    <!-- Main Content -->
    <main class="flex-1 overflow-y-auto pb-24 p-4 space-y-6">
        <!-- Mission Title -->
        <section>
            <div class="flex items-center space-x-2 mb-1">
                <span class="w-2 h-2 bg-accent rounded-full animate-pulse"></span>
                <span class="text-xs uppercase tracking-widest text-secondary font-mono">Sequence Complete</span>
            </div>
            <h1 class="text-text-phosphor tracking-tighter text-[32px] font-bold leading-none uppercase break-words border-l-4 border-primary pl-4">
                Turbo Kimchi Udon
            </h1>
            <div class="mt-2 flex space-x-4 text-xs font-mono text-text-muted">
                <span>ID: #990-AX</span>
                <span>DUR: 12m 45s</span>
            </div>
        </section>

        <!-- Metrics Grid -->
        <section class="grid grid-cols-1 gap-4">
            <!-- Zero Cleanup Toggle -->
            <div class="bg-panel-dark p-5 border border-primary/30 rounded relative overflow-hidden group">
                <div class="absolute top-0 right-0 p-1">
                    <span class="material-symbols-outlined text-primary/20 text-4xl group-hover:text-primary/10 transition-colors">cleaning_services</span>
                </div>
                <label class="flex items-center justify-between cursor-pointer w-full z-10 relative">
                    <div>
                        <h3 class="text-secondary text-sm font-bold uppercase tracking-wider mb-1">Hull Integrity</h3>
                        <p class="text-xs text-text-muted font-mono">Zero cleanup achieved?</p>
                    </div>
                    <div class="relative inline-flex items-center cursor-pointer">
                        <input class="sr-only peer" type="checkbox" value=""/>
                        <div class="w-14 h-8 bg-[#111] peer-focus:outline-none border border-slate-700 rounded-sm peer dark:bg-[#000] peer-checked:after:translate-x-full rtl:peer-checked:after:-translate-x-full peer-checked:after:border-white after:content-[''] after:absolute after:top-[4px] after:start-[4px] after:bg-slate-500 after:border-gray-300 after:border after:rounded-sm after:h-6 after:w-6 after:transition-all dark:border-gray-600 peer-checked:bg-primary/20 peer-checked:border-primary peer-checked:after:bg-primary border-glow"></div>
                    </div>
                </label>
            </div>

            <!-- Flavor Output Slider -->
            <div class="bg-panel-dark p-5 border border-slate-800 rounded relative">
                <div class="flex justify-between items-end mb-4">
                    <div>
                        <h3 class="text-warning text-sm font-bold uppercase tracking-wider mb-1">Flavor Output</h3>
                        <p class="text-xs text-text-muted font-mono">Rate efficiency</p>
                    </div>
                    <span class="text-2xl font-bold text-text-phosphor font-mono">85<span class="text-sm text-text-muted">%</span></span>
                </div>
                <div class="relative w-full h-8 flex items-center">
                    <input class="w-full h-2 bg-slate-800 appearance-none cursor-pointer rounded-none z-10 relative" max="100" min="0" type="range" value="85"/>
                    <!-- Tick marks visual -->
                    <div class="absolute top-1/2 left-0 w-full flex justify-between px-1 -translate-y-1/2 pointer-events-none opacity-30">
                        <div class="w-px h-3 bg-white"></div>
                        <div class="w-px h-2 bg-white"></div>
                        <div class="w-px h-2 bg-white"></div>
                        <div class="w-px h-2 bg-white"></div>
                        <div class="w-px h-3 bg-white"></div>
                    </div>
                </div>
                <div class="flex justify-between text-[10px] uppercase text-text-muted font-mono mt-2">
                    <span>Edible</span>
                    <span>Fuel</span>
                    <span>God Tier</span>
                </div>
            </div>
        </section>

        <!-- Consumables / Inventory Adjustment -->
        <section>
            <div class="flex justify-between items-center mb-3 border-b border-slate-800 pb-2">
                <h3 class="text-sm font-bold uppercase tracking-widest text-text-muted">Consumables Used</h3>
                <span class="text-[10px] bg-slate-800 text-white px-2 py-0.5 rounded font-mono">AUTO-DEC</span>
            </div>
            <div class="space-y-2">
                <!-- Item 1 -->
                <div class="flex items-center justify-between bg-panel-dark p-3 border-l-2 border-transparent hover:border-secondary transition-colors group">
                    <div class="flex items-center space-x-3">
                        <div class="text-secondary">
                            <span class="material-symbols-outlined" style="font-size: 20px;">egg</span>
                        </div>
                        <div class="flex flex-col">
                            <span class="text-sm font-bold text-text-phosphor">Large Eggs</span>
                            <span class="text-[10px] text-text-muted font-mono">Qty: 2</span>
                        </div>
                    </div>
                    <button class="flex items-center space-x-1 px-2 py-1 bg-black border border-slate-700 hover:border-warning text-xs text-text-muted hover:text-warning transition-all uppercase tracking-wider font-mono">
                        <span class="material-symbols-outlined" style="font-size: 14px;">refresh</span>
                        <span>Restock</span>
                    </button>
                </div>
                <!-- Item 2 -->
                <div class="flex items-center justify-between bg-panel-dark p-3 border-l-2 border-transparent hover:border-secondary transition-colors group">
                    <div class="flex items-center space-x-3">
                        <div class="text-secondary">
                            <span class="material-symbols-outlined" style="font-size: 20px;">ramen_dining</span>
                        </div>
                        <div class="flex flex-col">
                            <span class="text-sm font-bold text-text-phosphor">Kimchi (Jar)</span>
                            <span class="text-[10px] text-text-muted font-mono">Qty: 100g</span>
                        </div>
                    </div>
                    <button class="flex items-center space-x-1 px-2 py-1 bg-black border border-slate-700 hover:border-warning text-xs text-text-muted hover:text-warning transition-all uppercase tracking-wider font-mono">
                        <span class="material-symbols-outlined" style="font-size: 14px;">refresh</span>
                        <span>Restock</span>
                    </button>
                </div>
                <!-- Item 3 -->
                <div class="flex items-center justify-between bg-panel-dark p-3 border-l-2 border-transparent hover:border-secondary transition-colors group">
                    <div class="flex items-center space-x-3">
                        <div class="text-secondary">
                            <span class="material-symbols-outlined" style="font-size: 20px;">water_drop</span>
                        </div>
                        <div class="flex flex-col">
                            <span class="text-sm font-bold text-text-phosphor">Udon Noodles</span>
                            <span class="text-[10px] text-text-muted font-mono">Qty: 1 Pack</span>
                        </div>
                    </div>
                    <button class="flex items-center space-x-1 px-2 py-1 bg-black border border-slate-700 hover:border-warning text-xs text-text-muted hover:text-warning transition-all uppercase tracking-wider font-mono">
                        <span class="material-symbols-outlined" style="font-size: 14px;">refresh</span>
                        <span>Restock</span>
                    </button>
                </div>
            </div>
        </section>

        <!-- Notes Terminal -->
        <section class="pt-2">
            <div class="relative">
                <div class="absolute top-0 left-0 px-2 py-1 bg-slate-800 text-[10px] font-mono text-white uppercase tracking-wider rounded-br transform -translate-y-1/2 ml-2">Field Notes</div>
                <textarea class="w-full bg-black border border-slate-700 text-secondary font-mono text-sm p-4 pt-6 focus:border-primary focus:ring-0 focus:outline-none rounded-sm min-h-[100px] placeholder-slate-700" placeholder="// Enter optional observations..."></textarea>
            </div>
        </section>
    </main>

    <!-- Footer Action -->
    <footer class="fixed bottom-0 w-full max-w-md bg-background-dark/95 backdrop-blur-sm border-t border-slate-800 p-4 z-40">
        <button class="group relative w-full overflow-hidden bg-primary text-white font-bold uppercase tracking-widest py-4 px-6 rounded-sm shadow-[0_0_20px_rgba(244,52,113,0.3)] hover:shadow-[0_0_30px_rgba(244,52,113,0.6)] transition-all active:scale-[0.98]">
            <div class="absolute inset-0 w-full h-full bg-[linear-gradient(45deg,transparent_25%,rgba(255,255,255,0.2)_50%,transparent_75%)] -translate-x-full group-hover:animate-shimmer"></div>
            <div class="flex items-center justify-center space-x-2 relative z-10">
                <span class="material-symbols-outlined">save</span>
                <span>Commit to Database</span>
            </div>
        </button>
    </footer>
</div>
