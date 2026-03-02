<script lang="ts">
    // Screen 1: Night Market - The Stash
</script>

<div class="flex-1 flex flex-col relative w-full max-w-md mx-auto h-screen bg-background-dark border-x border-surface-dark shadow-2xl">
    <!-- Header / System Status -->
    <header class="flex-none p-4 pb-2 border-b border-surface-dark bg-background-dark/95 backdrop-blur-sm z-40">
        <div class="flex items-center justify-between mb-2">
            <div class="flex items-center gap-2 text-primary">
                <span class="material-symbols-outlined text-2xl animate-pulse">terminal</span>
                <h1 class="text-xl font-bold tracking-tight text-white glitch-text">THE STASH</h1>
            </div>
            <div class="flex items-center gap-1">
                <span class="h-2 w-2 rounded-full bg-neon-cyan animate-pulse"></span>
                <span class="text-xs font-bold text-neon-cyan tracking-widest">ONLINE</span>
            </div>
        </div>
        <!-- Ticker -->
        <div class="bg-surface-dark/50 border border-surface-dark p-2 rounded flex items-center justify-between">
            <div class="flex items-center gap-2">
                <span class="text-xs text-text-muted font-mono">SYSTEM STATUS:</span>
                <span class="text-sm font-bold text-white">12 ITEMS</span>
            </div>
            <div class="flex items-center gap-2">
                <span class="text-xs text-primary font-bold animate-pulse">2 CRITICAL</span>
                <span class="material-symbols-outlined text-primary text-sm">warning</span>
            </div>
        </div>
    </header>

    <!-- Quick Add Ribbon -->
    <div class="flex-none py-3 pl-4 border-b border-surface-dark bg-background-dark/50">
        <p class="text-[10px] text-text-muted font-mono tracking-widest mb-2">QUICK INJECT //</p>
        <div class="flex gap-3 overflow-x-auto no-scrollbar pr-4">
            <!-- Quick Add Item -->
            <button class="flex items-center gap-2 px-3 py-2 bg-surface-dark border border-surface-dark rounded hover:border-neon-cyan transition-colors group whitespace-nowrap">
                <span class="text-lg">🥚</span>
                <span class="text-xs font-bold text-text-muted group-hover:text-neon-cyan">EGGS</span>
                <span class="material-symbols-outlined text-[10px] text-text-muted">add</span>
            </button>
            <button class="flex items-center gap-2 px-3 py-2 bg-surface-dark border border-surface-dark rounded hover:border-neon-cyan transition-colors group whitespace-nowrap">
                <span class="text-lg">🍜</span>
                <span class="text-xs font-bold text-text-muted group-hover:text-neon-cyan">RAMEN</span>
                <span class="material-symbols-outlined text-[10px] text-text-muted">add</span>
            </button>
            <button class="flex items-center gap-2 px-3 py-2 bg-surface-dark border border-surface-dark rounded hover:border-neon-cyan transition-colors group whitespace-nowrap">
                <span class="text-lg">🥬</span>
                <span class="text-xs font-bold text-text-muted group-hover:text-neon-cyan">KIMCHI</span>
                <span class="material-symbols-outlined text-[10px] text-text-muted">add</span>
            </button>
            <button class="flex items-center gap-2 px-3 py-2 bg-surface-dark border border-surface-dark rounded hover:border-neon-cyan transition-colors group whitespace-nowrap">
                <span class="text-lg">🥩</span>
                <span class="text-xs font-bold text-text-muted group-hover:text-neon-cyan">SPAM</span>
                <span class="material-symbols-outlined text-[10px] text-text-muted">add</span>
            </button>
            <button class="flex items-center gap-2 px-3 py-2 bg-surface-dark border border-surface-dark rounded hover:border-neon-cyan transition-colors group whitespace-nowrap">
                <span class="text-lg">🧅</span>
                <span class="text-xs font-bold text-text-muted group-hover:text-neon-cyan">ONION</span>
                <span class="material-symbols-outlined text-[10px] text-text-muted">add</span>
            </button>
        </div>
    </div>

    <!-- The Grid (Scrollable Area) -->
    <div class="flex-1 overflow-y-auto p-4 bg-[url('https://www.transparenttextures.com/patterns/dark-matter.png')]">
        <div class="grid grid-cols-3 gap-3 pb-24">
            <!-- Grid Slot 1: Protein (Critical) -->
            <div class="relative group aspect-square bg-surface-dark border border-primary/50 rounded flex flex-col p-2 hover:border-primary transition-all cursor-pointer shadow-[0_0_10px_rgba(244,52,113,0.1)]">
                <div class="absolute top-1 right-1 px-1 bg-primary/20 rounded border border-primary">
                    <span class="text-[8px] font-bold text-primary font-mono block leading-none py-0.5">1 DAY</span>
                </div>
                <div class="flex-1 flex items-center justify-center">
                    <span class="text-3xl filter drop-shadow-[0_0_5px_rgba(255,255,255,0.5)]">🥩</span>
                </div>
                <div class="space-y-1">
                    <p class="text-[10px] font-bold text-text-muted uppercase tracking-wider text-center group-hover:text-primary">Protein</p>
                    <div class="h-1 w-full bg-background-dark rounded-full overflow-hidden">
                        <div class="h-full bg-primary w-[20%]"></div>
                    </div>
                </div>
            </div>
            <!-- Grid Slot 2: Greens -->
            <div class="relative group aspect-square bg-surface-dark border border-surface-dark hover:border-neon-cyan rounded flex flex-col p-2 transition-all cursor-pointer">
                <div class="absolute top-1 right-1">
                    <span class="text-[8px] font-bold text-text-muted font-mono block leading-none py-0.5">5 DAYS</span>
                </div>
                <div class="flex-1 flex items-center justify-center">
                    <span class="text-3xl filter drop-shadow-[0_0_5px_rgba(5,217,232,0.3)]">🥦</span>
                </div>
                <div class="space-y-1">
                    <p class="text-[10px] font-bold text-text-muted uppercase tracking-wider text-center group-hover:text-neon-cyan">Greens</p>
                    <div class="h-1 w-full bg-background-dark rounded-full overflow-hidden">
                        <div class="h-full bg-neon-yellow w-[80%] shadow-[0_0_5px_#D1F700]"></div>
                    </div>
                </div>
            </div>
            <!-- Grid Slot 3: Carbs -->
            <div class="relative group aspect-square bg-surface-dark border border-surface-dark hover:border-neon-cyan rounded flex flex-col p-2 transition-all cursor-pointer">
                <div class="absolute top-1 right-1">
                    <span class="text-[8px] font-bold text-text-muted font-mono block leading-none py-0.5">OK</span>
                </div>
                <div class="flex-1 flex items-center justify-center">
                    <span class="text-3xl">🍚</span>
                </div>
                <div class="space-y-1">
                    <p class="text-[10px] font-bold text-text-muted uppercase tracking-wider text-center group-hover:text-neon-cyan">Rice</p>
                    <div class="h-1 w-full bg-background-dark rounded-full overflow-hidden">
                        <div class="h-full bg-neon-yellow w-[40%] shadow-[0_0_5px_#D1F700]"></div>
                    </div>
                </div>
            </div>
            <!-- Grid Slot 4: Sauces -->
            <div class="relative group aspect-square bg-surface-dark border border-surface-dark hover:border-neon-cyan rounded flex flex-col p-2 transition-all cursor-pointer">
                <div class="flex-1 flex items-center justify-center">
                    <span class="text-3xl">🌶️</span>
                </div>
                <div class="space-y-1">
                    <p class="text-[10px] font-bold text-text-muted uppercase tracking-wider text-center group-hover:text-neon-cyan">Spices</p>
                    <div class="h-1 w-full bg-background-dark rounded-full overflow-hidden">
                        <div class="h-full bg-neon-yellow w-[90%] shadow-[0_0_5px_#D1F700]"></div>
                    </div>
                </div>
            </div>
            <!-- Grid Slot 5: Dairy (Warning) -->
            <div class="relative group aspect-square bg-surface-dark border border-neon-yellow/30 hover:border-neon-yellow rounded flex flex-col p-2 transition-all cursor-pointer">
                <div class="absolute top-1 right-1 px-1 bg-neon-yellow/10 rounded border border-neon-yellow/50">
                    <span class="text-[8px] font-bold text-neon-yellow font-mono block leading-none py-0.5">2 DAYS</span>
                </div>
                <div class="flex-1 flex items-center justify-center">
                    <span class="text-3xl">🧀</span>
                </div>
                <div class="space-y-1">
                    <p class="text-[10px] font-bold text-text-muted uppercase tracking-wider text-center group-hover:text-neon-yellow">Dairy</p>
                    <div class="h-1 w-full bg-background-dark rounded-full overflow-hidden">
                        <div class="h-full bg-neon-yellow w-[15%] shadow-[0_0_5px_#D1F700]"></div>
                    </div>
                </div>
            </div>
            <!-- Grid Slot 6: Empty State -->
            <div class="relative group aspect-square bg-surface-dark/30 border border-surface-dark border-dashed hover:border-text-muted rounded flex flex-col p-2 transition-all cursor-pointer items-center justify-center">
                <span class="material-symbols-outlined text-surface-dark text-4xl group-hover:text-text-muted transition-colors">add_circle</span>
                <span class="text-[8px] font-mono text-surface-dark mt-1 group-hover:text-text-muted">EMPTY SLOT</span>
            </div>
             <!-- Grid Slot 7: Empty State -->
             <div class="relative group aspect-square bg-surface-dark/30 border border-surface-dark border-dashed hover:border-text-muted rounded flex flex-col p-2 transition-all cursor-pointer items-center justify-center">
                <span class="material-symbols-outlined text-surface-dark text-4xl group-hover:text-text-muted transition-colors">add_circle</span>
                <span class="text-[8px] font-mono text-surface-dark mt-1 group-hover:text-text-muted">EMPTY SLOT</span>
            </div>
             <!-- Grid Slot 8: Empty State -->
             <div class="relative group aspect-square bg-surface-dark/30 border border-surface-dark border-dashed hover:border-text-muted rounded flex flex-col p-2 transition-all cursor-pointer items-center justify-center">
                <span class="material-symbols-outlined text-surface-dark text-4xl group-hover:text-text-muted transition-colors">add_circle</span>
                <span class="text-[8px] font-mono text-surface-dark mt-1 group-hover:text-text-muted">EMPTY SLOT</span>
            </div>
             <!-- Grid Slot 9: Empty State -->
             <div class="relative group aspect-square bg-surface-dark/30 border border-surface-dark border-dashed hover:border-text-muted rounded flex flex-col p-2 transition-all cursor-pointer items-center justify-center">
                <span class="material-symbols-outlined text-surface-dark text-4xl group-hover:text-text-muted transition-colors">add_circle</span>
                <span class="text-[8px] font-mono text-surface-dark mt-1 group-hover:text-text-muted">EMPTY SLOT</span>
            </div>
        </div>
    </div>

    <!-- Footer / Controls -->
    <div class="flex-none p-4 pt-0 bg-background-dark/95 backdrop-blur z-40 relative">
        <!-- Floating Action Button for Scan (Positioned absolutely to overlap content slightly) -->
        <div class="absolute -top-6 right-4">
            <button class="h-14 w-14 rounded-full bg-surface-dark border border-neon-cyan text-white shadow-[0_0_15px_rgba(5,217,232,0.3)] flex items-center justify-center hover:bg-neon-cyan hover:text-black transition-all transform hover:scale-105 active:scale-95 group">
                <span class="material-symbols-outlined text-3xl group-hover:animate-spin">qr_code_scanner</span>
            </button>
        </div>
        <!-- Initiate Sequence Button -->
        <a href="/drop" class="w-full h-14 mt-4 bg-primary text-white font-bold text-lg tracking-widest uppercase hover:bg-primary/90 active:bg-primary/80 transition-all shadow-[0_0_20px_rgba(244,52,113,0.4)] flex items-center justify-center gap-2 group relative overflow-hidden">
            <!-- Button Glitch Effect Overlay -->
            <div class="absolute inset-0 bg-white/10 translate-x-[-100%] group-hover:translate-x-[100%] transition-transform duration-500 skew-x-12"></div>
            <span class="material-symbols-outlined group-hover:animate-pulse">rocket_launch</span>
            <span>Initiate Sequence</span>
        </a>

        <!-- Bottom Nav -->
        <div class="flex gap-2 border-t border-surface-dark pt-4 mt-4">
            <a class="flex flex-1 flex-col items-center justify-end gap-1 text-primary" href="/">
                <span class="material-symbols-outlined text-2xl" style="font-variation-settings: 'FILL' 1;">kitchen</span>
                <p class="text-[10px] font-bold uppercase tracking-wider">Stash</p>
            </a>
            <a class="flex flex-1 flex-col items-center justify-end gap-1 text-text-muted hover:text-white transition-colors" href="/drop">
                <span class="material-symbols-outlined text-2xl">style</span>
                <p class="text-[10px] font-bold uppercase tracking-wider">Drop</p>
            </a>
            <a class="flex flex-1 flex-col items-center justify-end gap-1 text-text-muted hover:text-white transition-colors" href="/blueprint">
                <span class="material-symbols-outlined text-2xl">architecture</span>
                <p class="text-[10px] font-bold uppercase tracking-wider">Blueprint</p>
            </a>
            <a class="flex flex-1 flex-col items-center justify-end gap-1 text-text-muted hover:text-white transition-colors" href="/kitchen">
                <span class="material-symbols-outlined text-2xl">microwave</span>
                <p class="text-[10px] font-bold uppercase tracking-wider">Kitchen</p>
            </a>
            <a class="flex flex-1 flex-col items-center justify-end gap-1 text-text-muted hover:text-white transition-colors" href="/debrief">
                <span class="material-symbols-outlined text-2xl">insights</span>
                <p class="text-[10px] font-bold uppercase tracking-wider">Debrief</p>
            </a>
        </div>
    </div>
</div>
