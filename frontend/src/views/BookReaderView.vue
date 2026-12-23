<script setup lang="ts">
import { computed, ref, watch } from 'vue';
import { RouterLink, useRoute } from 'vue-router';
import Button from 'primevue/button';
import { ApiError, fetchBook, libraryRequest } from '@/service/digipusApi';
import type { Book } from '@/data/books';
import { useDemoAuth } from '@/composables/useDemoAuth';
import { useReadingProgress } from '@/composables/useReadingProgress';

const route = useRoute();
const { memberId } = useDemoAuth();
const { progress, setPage } = useReadingProgress();
const book = ref<Book>();
const pageCount = ref(0);
const selectedPage = ref<number>();
const loading = ref(false);
const saving = ref(false);
const error = ref('');
const imageError = ref(false);
const page = computed(() => Math.max(1, Math.min(pageCount.value, selectedPage.value ?? (book.value ? progress.value[book.value.id]?.page : 1) ?? 1)));
const pageUrl = computed(() => book.value
    ? '/api/books/' + encodeURIComponent(book.value.id) + '/reader/pages/' + page.value : '');

watch([() => route.params.id, memberId], async ([id, owner], _, onCleanup) => {
    let current = true;
    onCleanup(() => { current = false; });
    book.value = undefined;
    pageCount.value = 0;
    selectedPage.value = undefined;
    error.value = '';
    loading.value = false;
    if (typeof id !== 'string' || !owner) return;
    loading.value = true;
    try {
        const [metadata, reader] = await Promise.all([
            fetchBook(id), libraryRequest<{ pageCount: number }>('/api/books/' + encodeURIComponent(id) + '/reader')
        ]);
        if (!current) return;
        book.value = metadata;
        pageCount.value = reader.pageCount;
    } catch (cause) {
        if (!current) return;
        error.value = cause instanceof ApiError && cause.status === 404
            ? 'Buku atau PDF belum tersedia.'
            : cause instanceof ApiError && (cause.status === 401 || cause.status === 403)
                ? 'Buku memerlukan pinjaman aktif. Periksa statusnya di Rak Saya.'
                : 'Buku gagal dimuat. Coba buka kembali dari Rak Saya.';
    } finally {
        if (current) loading.value = false;
    }
}, { immediate: true });

watch(pageUrl, () => { imageError.value = false; });

async function movePage(delta: number) {
    if (!book.value || saving.value) return;
    const currentId = book.value.id;
    const nextPage = page.value + delta;
    saving.value = true;
    error.value = '';
    try {
        await setPage(currentId, nextPage, pageCount.value);
        if (book.value?.id === currentId) selectedPage.value = nextPage;
    } catch {
        error.value = 'Gagal membuka halaman. Periksa masa pinjaman di Rak Saya.';
    } finally {
        saving.value = false;
    }
}
</script>

<template>
    <section class="mx-auto grid max-w-4xl gap-4" aria-labelledby="reader-heading">
        <RouterLink :to="{ name: 'my-shelf' }" class="justify-self-start underline">Kembali ke Rak Saya</RouterLink>
        <article class="card">
            <h1 id="reader-heading" class="text-3xl font-semibold">{{ book?.title ?? 'Baca Buku' }}</h1>
            <p v-if="loading" role="status">Memuat buku…</p>
            <p v-if="!memberId">Masuk sebagai anggota dengan pinjaman aktif untuk membaca.</p>
            <p v-if="error" role="alert">{{ error }}</p>
            <template v-if="book && pageCount">
                <p>{{ book.author }}</p>
                <p v-if="imageError" role="alert">Halaman tidak dapat dimuat. Cek status pinjaman atau muat ulang.</p>
                <img v-else :key="pageUrl" :src="pageUrl" :alt="'Halaman ' + page + ' dari ' + book.title"
                    class="mx-auto block max-w-full rounded" @error="imageError = true" />
                <nav class="mt-4 flex flex-wrap items-center justify-between gap-3" aria-label="Navigasi halaman buku">
                    <Button label="Sebelumnya" severity="secondary" outlined :disabled="saving || page <= 1" @click="movePage(-1)" />
                    <span role="status">Halaman {{ page }} dari {{ pageCount }}</span>
                    <Button label="Berikutnya" :disabled="saving || page >= pageCount" @click="movePage(1)" />
                </nav>
            </template>
        </article>
    </section>
</template>
