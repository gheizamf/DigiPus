<script setup lang="ts">
import { RouterLink } from 'vue-router';
</script>

<template>
    <section class="card mx-auto max-w-xl" aria-labelledby="missing-page-heading">
        <h1 id="missing-page-heading" class="text-3xl font-semibold">Halaman tidak ditemukan</h1>
        <p class="mt-2">Coba buka Katalog untuk mencari buku atau kembali ke Beranda.</p>
        <div class="mt-4 flex flex-wrap gap-2">
            <RouterLink :to="{ name: 'home' }" class="p-button">Ke Beranda</RouterLink>
            <RouterLink :to="{ name: 'catalog' }" class="p-button p-button-outlined">Buka Katalog</RouterLink>
        </div>
    </section>
</template>
