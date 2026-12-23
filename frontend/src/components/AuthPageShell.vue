<script setup lang="ts">
defineProps<{ title: string; icon: string }>();
</script>

<template>
    <section class="auth-shell" aria-labelledby="auth-page-title">
        <header class="auth-header">
            <span class="auth-icon" aria-hidden="true"><i :class="icon"></i></span>
            <div class="min-w-0">
                <h1 id="auth-page-title">{{ title }}</h1>
                <slot name="intro" />
            </div>
        </header>
        <div class="auth-body"><slot /></div>
        <footer v-if="$slots.footer" class="auth-footer"><slot name="footer" /></footer>
    </section>
</template>

<style scoped>
.auth-shell { width: min(100%, 34rem); margin-inline: auto; background: var(--surface-card); border: 1px solid var(--surface-border); border-radius: var(--content-border-radius, .75rem); }
.auth-header { display: flex; gap: .85rem; align-items: flex-start; padding: clamp(1rem, 4vw, 1.75rem); border-block-end: 1px solid var(--surface-border); }
.auth-icon { flex: none; display: grid; place-items: center; width: 2.75rem; height: 2.75rem; background: var(--surface-hover); color: var(--primary-color); border-radius: .6rem; }
.auth-header h1 { margin: 0; font-size: clamp(1.35rem, 4vw, 1.85rem); font-weight: 650; overflow-wrap: anywhere; }
.auth-header :deep(p) { color: var(--text-color-secondary); margin: .4rem 0 0; }
.auth-body, .auth-footer { padding: clamp(1rem, 4vw, 1.75rem); }
.auth-footer { border-block-start: 1px solid var(--surface-border); }
</style>
