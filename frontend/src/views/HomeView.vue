<script setup lang="ts">
import { computed, onMounted, onUnmounted, ref } from 'vue';
import { RouterLink, useRoute } from 'vue-router';
import { books, rememberCatalogBook } from '@/data/books';
import type { Book } from '@/data/books';
import { fetchCatalog } from '@/service/digipusApi';
import { useDemoAuth } from '@/composables/useDemoAuth';
import { useDemoLibrary } from '@/composables/useDemoLibrary';
import { useReadingProgress } from '@/composables/useReadingProgress';
import CollectionBookCard from '@/components/CollectionBookCard.vue';
import '@/assets/collection-pages.css';
import CatalogSearchForm from '@/components/CatalogSearchForm.vue';
import heroImage from '@/assets/aksara-library.png';

const route = useRoute();
const { member } = useDemoAuth();
const { borrowedBookIds } = useDemoLibrary();
const { progress } = useReadingProgress();
const featured = ref<Book[]>([]);
const featuredError = ref('');
let request: AbortController | undefined;

async function loadFeatured() {
    request?.abort();
    const current = new AbortController();
    request = current;
    try {
        const { items } = await fetchCatalog('', '', 0, current.signal);
        if (current.signal.aborted) return;
        featured.value = items.slice(0, 3);
        featured.value.forEach(rememberCatalogBook);
        featuredError.value = '';
    } catch {
        if (!current.signal.aborted) featuredError.value = 'Pilihan koleksi belum dapat dimuat. Buka Katalog atau coba lagi.';
    }
}
onMounted(() => {
    void loadFeatured();
    window.addEventListener('focus', loadFeatured);
});
onUnmounted(() => {
    request?.abort();
    window.removeEventListener('focus', loadFeatured);
});
const reading = computed(() => books
    .filter((book) => borrowedBookIds.value.includes(book.id))
    .map((book) => ({ book, position: progress.value[book.id] }))
    .sort((first, second) => (second.position?.updatedAt ?? 0) - (first.position?.updatedAt ?? 0)));
</script>

<template>
    <div class="collection-page">
        <section class="digipus-hero" aria-labelledby="home-heading">
            <img :src="heroImage" alt="" fetchpriority="high" class="digipus-hero-image" />
            <div class="digipus-hero-content">
                <h1 id="home-heading">{{ member ? 'Selamat membaca, ' + member.name : 'Temukan bacaanmu di DigiPus' }}</h1>
                <p class="mt-2">{{ member && route.query.sambutan === '1' ? 'Akunmu siap. Pilih e-book pertama untuk mulai membaca.' : 'Cari buku dan lanjutkan membaca dari tempat terakhir.' }}</p>
                <RouterLink :to="{ name: 'catalog' }" class="p-button mt-5">Jelajahi katalog</RouterLink>
            </div>
        </section>

        <section class="collection-surface digipus-mobile-search">
            <CatalogSearchForm input-id="home-search" />
        </section>

        <section v-if="member && reading.length" class="collection-surface" aria-labelledby="continue-heading">
            <header class="collection-layout-row mb-4">
                <h2 id="continue-heading">Lanjutkan bacaan</h2>
                <RouterLink :to="{ name: 'my-shelf' }" class="underline">Buka Rak Saya</RouterLink>
            </header>
            <ul class="collection-rows">
                <li v-for="{ book, position } in reading" :key="book.id" class="collection-row">
                    <div class="collection-row-main">
                        <h3>{{ book.title }}</h3>
                        <p v-if="position" class="collection-meta">Halaman {{ position.page }} dari {{ position.total }}</p>
                        <p v-else>{{ book.author }}</p>
                    </div>
                    <RouterLink :to="{ name: 'book-reader', params: { id: book.id } }" class="p-button p-button-outlined p-button-sm">
                        {{ position ? 'Lanjut membaca' : 'Mulai membaca' }}
                    </RouterLink>
                </li>
            </ul>
        </section>

        <p v-if="featuredError" role="status">{{ featuredError }}</p>
        <section v-if="featured.length" aria-labelledby="featured-heading">
            <header class="collection-layout-row mb-4">
                <h2 id="featured-heading">Pilihan dari koleksi</h2>
                <RouterLink :to="{ name: 'catalog' }" class="underline">Lihat semua buku</RouterLink>
            </header>
            <ul class="collection-grid">
                <li v-for="book in featured" :key="book.id"><CollectionBookCard :book="book" /></li>
            </ul>
        </section>
    </div>
</template>
