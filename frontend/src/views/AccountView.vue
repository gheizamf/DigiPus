<script setup lang="ts">
import { RouterLink } from 'vue-router';
import Tag from 'primevue/tag';
import { useDemoAuth } from '@/composables/useDemoAuth';
import { useNotifications } from '@/composables/useNotifications';
import '@/assets/collection-pages.css';

const { member } = useDemoAuth();
const { unreadCount } = useNotifications();
</script>

<template>
    <section v-if="member" class="collection-page" aria-labelledby="account-heading">
        <header class="collection-heading">
            <h1 id="account-heading">Akun Saya</h1>
            <p>Lihat identitas dan status akun anggota DigiPus.</p>
        </header>

        <section class="collection-surface" aria-labelledby="profile-heading">
            <h2 id="profile-heading">Profil anggota</h2>
            <dl class="mt-4 grid gap-4 sm:grid-cols-2">
                <div><dt class="font-semibold">Nama</dt><dd class="m-0 wrap-anywhere">{{ member.name }}</dd></div>
                <div><dt class="font-semibold">Email</dt><dd class="m-0 wrap-anywhere">{{ member.email }}</dd></div>
                <div><dt class="font-semibold">Status email</dt><dd class="m-0 mt-1"><Tag severity="success" :value="member.verified ? 'Terverifikasi' : 'Belum terverifikasi'" /></dd></div>
            </dl>
        </section>

        <section class="collection-surface collection-layout-row" aria-labelledby="account-notices">
            <div>
                <h2 id="account-notices">Notifikasi</h2>
                <p class="mt-2">{{ unreadCount ? unreadCount + ' notifikasi belum dibaca.' : 'Tidak ada notifikasi belum dibaca.' }}</p>
            </div>
            <RouterLink :to="{ name: 'notifications' }" class="p-button">Buka notifikasi</RouterLink>
        </section>
    </section>
</template>
