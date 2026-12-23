<script setup lang="ts">
import { RouterLink, useRouter } from 'vue-router';
import Button from 'primevue/button';
import { ref } from 'vue';
import { useNotifications } from '@/composables/useNotifications';
import { useDemoAuth } from '@/composables/useDemoAuth';
import { useLayout } from '@/layout/composables/layout';
import AppConfigurator from './AppConfigurator.vue';
import CatalogSearchForm from '@/components/CatalogSearchForm.vue';

const router = useRouter();
const { unreadCount } = useNotifications();
const { session, signOut } = useDemoAuth();
const { toggleMenu, toggleDarkMode, isDarkTheme } = useLayout();

const logoutError = ref('');
const signingOut = ref(false);

async function leaveSession() {
    if (signingOut.value) return;
    logoutError.value = '';
    signingOut.value = true;
    try {
        const result = await signOut();
        if (!result.ok) {
            logoutError.value = result.message;
            return;
        }
        await router.replace({ name: 'catalog' });
    } finally {
        signingOut.value = false;
    }
}
</script>

<template>
    <header class="layout-topbar digipus-topbar">
        <div class="layout-topbar-logo-container">
            <button
                type="button"
                class="layout-menu-button layout-topbar-action"
                aria-label="Buka atau tutup sidebar"
                aria-controls="digipus-sidebar"
                @click="toggleMenu"
            >
                <i class="pi pi-bars" aria-hidden="true"></i>
            </button>

            <RouterLink to="/" class="layout-topbar-logo">
<!--                <i class="pi pi-book text-2xl" aria-hidden="true"></i>-->
                <span class="text-primary font-bold">DigiPus</span>
            </RouterLink>
        </div>

        <CatalogSearchForm class="digipus-topbar-search" input-id="topbar-search" />

        <div class="layout-topbar-actions items-center">
            <div class="layout-config-menu hidden sm:flex">
                <button
                    type="button"
                    class="layout-topbar-action"
                    :aria-label="isDarkTheme ? 'Gunakan mode terang' : 'Gunakan mode gelap'"
                    @click="toggleDarkMode"
                >
                    <i
                        :class="['pi', isDarkTheme ? 'pi-moon' : 'pi-sun']"
                        aria-hidden="true"
                    ></i>
                </button>

                <div class="relative">
                    <button
                        v-styleclass="{
                            selector: '@next',
                            enterFromClass: 'hidden',
                            enterActiveClass: 'p-anchored-overlay-enter-active',
                            leaveToClass: 'hidden',
                            leaveActiveClass: 'p-anchored-overlay-leave-active',
                            hideOnOutsideClick: true
                        }"
                        type="button"
                        class="layout-topbar-action layout-topbar-action-highlight"
                        aria-label="Pengaturan tema"
                    >
                        <i class="pi pi-palette" aria-hidden="true"></i>
                    </button>
                    <AppConfigurator />
                </div>
            </div>

            <nav class="flex items-center gap-2 sm:gap-3" aria-label="Akun DigiPus">
                <template v-if="session">
                    <RouterLink v-if="session.role === 'member'" :to="{ name: 'notifications' }"
                        class="layout-topbar-action relative" :aria-label="'Notifikasi, ' + unreadCount + ' belum dibaca'">
                        <i class="pi pi-bell" aria-hidden="true"></i>
                        <span v-if="unreadCount" class="absolute -top-1 -right-1 min-w-4 rounded-full px-1 text-xs leading-4"
                            style="background: var(--primary-color); color: var(--primary-contrast-color)" aria-hidden="true">{{ unreadCount }}</span>
                    </RouterLink>
                    <span class="hidden max-w-40 truncate sm:inline" :title="session.name">
                        {{ session.name }}
                    </span>

                    <Button
                        type="button"
                        label="Keluar"
                        severity="secondary"
                        outlined
                        size="small"
                        :loading="signingOut"
                        :disabled="signingOut"
                        @click="leaveSession"
                    />
                </template>

                <template v-else>
                    <RouterLink
                        :to="{ name: 'member-login' }"
                        class="p-button p-button-text p-button-sm"
                    >
                        Masuk
                    </RouterLink>
                    <RouterLink :to="{ name: 'member-register' }" class="p-button p-button-sm">
                        Daftar
                    </RouterLink>
                </template>
            </nav>
            <p v-if="logoutError" role="alert" class="absolute right-2 top-full max-w-xs rounded border bg-surface-0 p-2 dark:bg-surface-900">
                {{ logoutError }}
            </p>
        </div>
    </header>
</template>
