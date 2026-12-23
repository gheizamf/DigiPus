<script setup lang="ts">
import { RouterLink } from 'vue-router';
import AuthPageShell from '@/components/AuthPageShell.vue';
</script>

<template>
    <AuthPageShell title="Akses Ditolak" icon="pi pi-lock">
        <template #intro>
            <p>Halaman ini hanya bisa dibuka oleh petugas perpustakaan.</p>
        </template>

        <p class="m-0">Kamu sedang masuk sebagai anggota. Kamu tetap bisa mencari buku dan mengelola pinjamanmu.</p>

        <template #footer>
            <div class="flex flex-wrap items-center gap-3">
                <RouterLink :to="{ name: 'catalog' }" class="p-button">Kembali ke katalog</RouterLink>
                <RouterLink :to="{ name: 'my-shelf' }" class="p-button p-button-outlined">Buka Rak Saya</RouterLink>
            </div>
        </template>
    </AuthPageShell>
</template>
