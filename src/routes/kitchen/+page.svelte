<script lang="ts">
    // Screen 4: Live Kitchen (Cooking Mode)
</script>

<div class="bg-background-dark text-phosphor h-screen w-full overflow-hidden flex flex-col font-body selection:bg-neon-pink selection:text-void relative">
    <!-- Global CRT Scanline Texture -->
    <div class="scanline-overlay"></div>

    <!-- TOP BAR: Status HUD -->
    <header class="z-20 w-full bg-void/90 backdrop-blur-md border-b border-panel p-4 flex flex-col gap-2 shrink-0">
        <div class="flex justify-between items-end">
            <div>
                <p class="text-neon-cyan font-mono text-xs tracking-widest mb-1 opacity-80">SEQUENCE // ACTIVE</p>
                <div class="flex items-center gap-2">
                    <span class="material-symbols-outlined text-neon-cyan text-sm animate-pulse">circle</span>
                    <h1 class="text-phosphor font-display font-bold text-lg tracking-wide">STEP 03 <span class="text-steel">/ 05</span></h1>
                </div>
            </div>
            <div class="text-right">
                <p class="text-steel font-mono text-xs mb-1">T-MINUS</p>
                <p class="text-neon-yellow font-mono text-xl tracking-widest leading-none">00:12:45</p>
            </div>
        </div>
        <!-- Progress Bar -->
        <div class="w-full h-1 bg-panel rounded-full mt-1 overflow-hidden">
            <div class="h-full bg-neon-cyan w-3/5 shadow-[0_0_8px_rgba(5,217,232,0.8)]"></div>
        </div>
    </header>

    <!-- MAIN CONTENT: Action Zone -->
    <main class="relative flex-1 w-full h-full flex flex-col items-center justify-center overflow-hidden">
        <!-- Background Video/Image (Abstract Cooking) -->
        <div class="absolute inset-0 z-0 bg-void">
            <!-- Image with heavy darkening overlay -->
            <img alt="Close up of sizzling food in a pan with steam rising" class="w-full h-full object-cover opacity-40 grayscale contrast-125" src="https://lh3.googleusercontent.com/aida-public/AB6AXuBDM8-Bvt9vmlLty_60VPmGxVnopMbkjwjCQUdG_6m9jEosF1aJAYIOtjw92Nnqi_OTv8uAtVsOQW7WT8Clk7DDkUBGKlpw0SokV_9uh3q8NxZfnD91sjUK6E1kbCnrOxIE0dspq7-buIeQKPQOrNnkkCfUpizLmfTD0hjFLdyrUnCC3zKMR5UUvopFnomgSLvAS9XCt6_7yhEDN1oeQp7l6bXjk71xUzUcKvrWZETbdt7zM-mvikolbBEDovtlRE6y6gNEkc5wvuGl"/>
            <!-- Gradient Overlay for readability -->
            <div class="absolute inset-0 bg-gradient-to-t from-void via-void/80 to-transparent"></div>
            <div class="absolute inset-0 bg-gradient-to-b from-void via-transparent to-void"></div>
        </div>

        <!-- Navigation Hit Targets (Invisible but massive) -->
        <button aria-label="Previous Step" class="absolute left-0 top-0 bottom-32 w-24 z-10 flex items-center justify-start pl-4 group outline-none focus:outline-none">
            <div class="h-16 w-1 bg-steel/20 group-hover:bg-neon-pink/50 transition-colors rounded-r-full shadow-[0_0_10px_rgba(255,42,109,0)] group-hover:shadow-glow-pink"></div>
            <span class="material-symbols-outlined text-steel/50 group-hover:text-neon-pink text-4xl -ml-6 transition-all group-hover:translate-x-2">chevron_left</span>
        </button>
        <button aria-label="Next Step" class="absolute right-0 top-0 bottom-32 w-24 z-10 flex items-center justify-end pr-4 group outline-none focus:outline-none">
            <span class="material-symbols-outlined text-steel/50 group-hover:text-neon-cyan text-4xl -mr-6 transition-all group-hover:-translate-x-2">chevron_right</span>
            <div class="h-16 w-1 bg-steel/20 group-hover:bg-neon-cyan/50 transition-colors rounded-l-full shadow-[0_0_10px_rgba(5,217,232,0)] group-hover:shadow-glow-cyan"></div>
        </button>

        <!-- Central Instruction Stack -->
        <div class="relative z-10 flex flex-col items-center text-center px-8 w-full max-w-md gap-8">
            <!-- Instruction Text -->
            <div class="flex flex-col gap-2">
                <span class="text-neon-yellow font-mono text-xs border border-neon-yellow/30 bg-neon-yellow/10 px-2 py-0.5 w-fit mx-auto rounded-sm tracking-widest">ACTION REQUIRED</span>
                <h2 class="text-4xl md:text-5xl font-display font-bold text-phosphor leading-tight uppercase drop-shadow-lg">
                    Shake Basket <br/> <span class="text-transparent bg-clip-text bg-gradient-to-r from-neon-pink to-purple-500">Vigorously</span>
                </h2>
                <p class="text-steel font-mono text-sm mt-2 max-w-[280px] mx-auto">// Ensure even heat distribution. Do not drop contents.</p>
            </div>

            <!-- Integrated Interactive Timer -->
            <button class="group relative flex items-center justify-between gap-4 bg-void border border-neon-pink text-phosphor px-6 py-4 rounded hover:bg-neon-pink/10 transition-all active:scale-95 shadow-glow-pink w-full max-w-[300px]">
                <div class="flex flex-col items-start">
                    <span class="text-[10px] text-neon-pink font-mono uppercase tracking-widest group-hover:text-white transition-colors">Timer Module</span>
                    <span class="text-2xl font-mono font-bold leading-none">12:00</span>
                </div>
                <div class="h-10 w-10 rounded-full border border-neon-pink flex items-center justify-center bg-neon-pink text-void group-hover:bg-white group-hover:text-neon-pink transition-colors">
                    <span class="material-symbols-outlined icon-filled" style="font-variation-settings: 'FILL' 1;">play_arrow</span>
                </div>
                <!-- Corner decorative ticks -->
                <div class="absolute -top-1 -left-1 w-2 h-2 border-t border-l border-neon-pink"></div>
                <div class="absolute -bottom-1 -right-1 w-2 h-2 border-b border-r border-neon-pink"></div>
            </button>
        </div>
    </main>

    <!-- BOTTOM SHEET: The Terminal (Chat) -->
    <div class="relative z-30 shrink-0 w-full bg-panel border-t border-steel/20 backdrop-blur-md shadow-[0_-5px_20px_rgba(0,0,0,0.5)]">
        <!-- Decorative Top Bar of Terminal -->
        <div class="h-6 bg-void w-full flex items-center justify-between px-2 border-b border-steel/20">
            <div class="flex gap-1">
                <div class="w-2 h-2 rounded-full bg-neon-pink"></div>
                <div class="w-2 h-2 rounded-full bg-neon-yellow"></div>
                <div class="w-2 h-2 rounded-full bg-neon-cyan"></div>
            </div>
            <span class="font-mono text-[10px] text-steel tracking-widest">ENGINEER_V.2.4.0 // ONLINE</span>
            <a href="/debrief" class="text-neon-cyan hover:text-white text-[10px] font-mono tracking-widest uppercase ml-4">Finish &gt;</a>
        </div>
        <div class="p-4 flex flex-col gap-3">
            <!-- Chat History Area -->
            <div class="flex flex-col gap-2 max-h-[120px] overflow-y-auto no-scrollbar mask-image-b">
                <!-- AI Message -->
                <div class="flex gap-3 items-start opacity-50">
                    <span class="text-neon-cyan font-mono text-xs mt-0.5 shrink-0">&gt; SYS:</span>
                    <p class="text-steel font-mono text-xs leading-relaxed">
                        // Previous step completed.
                        <br/>Heating element at 400°F.
                    </p>
                </div>
                <!-- User Message -->
                <div class="flex gap-3 items-start justify-end">
                    <div class="bg-steel/10 rounded px-3 py-2 border-l-2 border-steel">
                        <p class="text-phosphor font-mono text-sm">
                            <span class="text-steel mr-2">// USR:</span>
                            No sesame oil?
                        </p>
                    </div>
                </div>
                <!-- AI Response (Active) -->
                <div class="flex gap-3 items-start animate-glitch-short">
                    <span class="text-neon-cyan font-mono text-sm mt-1 shrink-0">&gt; ENG:</span>
                    <div class="bg-neon-cyan/5 rounded-sm px-3 py-2 border-l-2 border-neon-cyan w-full">
                        <p class="text-phosphor font-mono text-sm leading-relaxed">
                            <span class="text-neon-cyan opacity-70">// RECOMMENDATION:</span><br/>
                            Sub peanut oil. 1:1 ratio. Flavor profile will shift to nutty. Smoke point is compatible.
                        </p>
                    </div>
                </div>
            </div>
            <!-- Input Area -->
            <div class="relative mt-2 flex items-center gap-2">
                <div class="relative flex-1">
                    <span class="absolute left-3 top-1/2 -translate-y-1/2 text-neon-pink font-mono text-lg animate-pulse">&gt;</span>
                    <input class="w-full bg-void border border-steel/30 rounded-sm py-3 pl-8 pr-4 text-sm font-mono text-phosphor focus:border-neon-pink focus:ring-0 focus:outline-none placeholder:text-steel/50" placeholder="Ask Engineer..." type="text"/>
                </div>
                <!-- Mic Trigger -->
                <button class="h-11 w-11 shrink-0 flex items-center justify-center rounded-sm border border-neon-pink bg-neon-pink/10 text-neon-pink hover:bg-neon-pink hover:text-void transition-colors shadow-glow-pink">
                    <span class="material-symbols-outlined">mic</span>
                </button>
            </div>
        </div>
    </div>
</div>
