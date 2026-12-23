<script setup lang="ts">
import { computed, onMounted, onUnmounted, ref, watch } from 'vue';
import { useRoute, useRouter } from 'vue-router';
import Button from 'primevue/button';
import InputText from 'primevue/inputtext';
import Message from 'primevue/message';
import CollectionBookCard from '@/components/CollectionBookCard.vue';
import { rememberCatalogBook } from '@/data/books';
import type { Book } from '@/data/books';
import { fetchCatalog } from '@/service/digipusApi';
import '@/assets/collection-pages.css';

const route = useRoute();
const router = useRouter();
const search = ref('');
const category = ref('');
const items = ref<Book[]>([]);
const loading = ref(false);
const error = ref('');
const hasNext = ref(false);
const retry = ref(0);
const reloadCatalog = () => { retry.value++; };
onMounted(() => window.addEventListener('focus', reloadCatalog));
onUnmounted(() => window.removeEventListener('focus', reloadCatalog));

const q = computed(() => typeof route.query.q === 'string' ? route.query.q.slice(0, 120) : '');
const selectedCategory = computed(() => typeof route.query.category === 'string' ? route.query.category.slice(0, 100) : '');
const page = computed(() => {
    const number = typeof route.query.page === 'string' ? Number(route.query.page) : 0;
    return Number.isInteger(number) && number >= 0 && number <= 10000 ? number : 0;
});

watch([q, selectedCategory], ([nextQ, nextCategory]) => {
    search.value = nextQ;
    category.value = nextCategory;
}, { immediate: true });

watch([q, selectedCategory, page, retry], async ([term, filter, index], _, onCleanup) => {
    const request = new AbortController();
    onCleanup(() => request.abort());
    loading.value = true;
    error.value = '';
    items.value = [];
    hasNext.value = false;

    try {
        const result = await fetchCatalog(term, filter, index, request.signal);
        if (request.signal.aborted) return;
        items.value = result.items;
        items.value.forEach(rememberCatalogBook);
        hasNext.value = result.hasNext;
    } catch (cause) {
        if (!request.signal.aborted) error.value = cause instanceof Error ? cause.message : 'Katalog gagal dimuat.';
    } finally {
        if (!request.signal.aborted) loading.value = false;
    }
}, { immediate: true });

function navigate(index = 0, term = search.value.trim(), filter = category.value.trim()) {
    return router.push({
        name: 'catalog',
        query: { q: term || undefined, category: filter || undefined, page: index ? String(index) : undefined }
    });
}
</script>

<template>
    <section class="collection-page" aria-labelledby="catalog-heading">
        <header class="collection-heading">
            <h1 id="catalog-heading">Katalog Buku</h1>
            <p>Cari buku berdasarkan judul, penulis, ISBN, atau kategori.</p>
        </header>

        <form class="collection-surface" @submit.prevent="navigate()">
            <div class="collection-filters" role="search" aria-label="Saring katalog">
                <div class="collection-filter">
                    <label for="book-search">Cari buku</label>
                    <InputText id="book-search" v-model="search" type="search" maxlength="120" placeholder="Misalnya, Merawat Bumi" />
                </div>
                <div class="collection-filter">
                    <label for="catalog-category">Kategori (opsional)</label>
                    <InputText id="catalog-category" v-model="category" maxlength="100" placeholder="Misalnya, Lingkungan" />
                </div>
            </div>
            <div class="collection-actions mt-3">
                <Button type="submit" label="Cari" icon="pi pi-search" />
                <Button v-if="q || selectedCategory" type="button" label="Reset filter" severity="secondary" text
                    @click="navigate(0, '', '')" />
            </div>
        </form>

        <p v-if="loading" role="status">Memuat katalog…</p>
        <div v-else-if="error" class="collection-surface collection-empty">
            <p role="alert">{{ error }}</p>
            <Button type="button" label="Coba lagi" @click="retry++" />
        </div>
        <template v-else>
            <ul v-if="items.length" class="collection-grid" aria-label="Hasil pencarian buku">
                <li v-for="book in items" :key="book.id"><CollectionBookCard :book="book" /></li>
            </ul>
            <div v-else class="collection-surface collection-empty">
                <h2>Tidak ada buku yang cocok</h2>
                <p>Coba kata kunci lain atau kosongkan kategori.</p>
            </div>

            <nav v-if="page || hasNext" class="collection-layout-row" aria-label="Halaman katalog">
                <Button type="button" label="Sebelumnya" severity="secondary" outlined :disabled="page === 0"
                    @click="navigate(page - 1, q, selectedCategory)" />
                <span>Halaman {{ page + 1 }}</span>
                <Button type="button" label="Berikutnya" :disabled="!hasNext"
                    @click="navigate(page + 1, q, selectedCategory)" />
            </nav>
        </template>
    </section>
</template>
