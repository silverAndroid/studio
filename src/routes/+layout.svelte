<script>
    import '../app.css';
</script>

<div class="min-h-screen flex flex-col relative overflow-hidden bg-background-dark text-text-phosphor selection:bg-neon-pink selection:text-white">
    <!-- Scanline Overlay -->
    <div class="fixed inset-0 scanlines z-50 pointer-events-none opacity-20"></div>
    <slot />
</div>
