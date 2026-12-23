<script setup lang="ts">
import { computed, ref, watch } from 'vue';
import Button from 'primevue/button';

const props = defineProps<{
    bookId: string;
}>();

const page = ref(1);
const pageCount = ref(0);
const pageImage = ref('');
const loadingMetadata = ref(false);
const loadingPage = ref(false);
const error = ref('');

const readerUrl = computed(() =>
    `/api/books/${encodeURIComponent(props.bookId)}/reader`
);

function responseMessage(status: number): string {
    if (status === 401) {
        return 'Masuk kembali untuk membaca buku.';
    }

    if (status === 403) {
        return 'Akses baca memerlukan pinjaman aktif.';
    }

    if (status === 404) {
        return 'Buku atau halaman belum tersedia.';
    }

    return 'Halaman gagal dimuat. Coba buka kembali pembaca.';
}

watch(readerUrl, async (url, _previous, onCleanup) => {
    const request = new AbortController();
    onCleanup(() => request.abort());

    pageCount.value = 0;
    page.value = 1;
    error.value = '';
    loadingMetadata.value = true;

    try {
        const response = await fetch(url, {
            credentials: 'same-origin',
            cache: 'no-store',
            signal: request.signal
        });

        if (request.signal.aborted) {
            return;
        }

        if (!response.ok) {
            error.value = responseMessage(response.status);
            return;
        }

        const result = await response.json();

        if (request.signal.aborted) {
            return;
        }

        if (!Number.isSafeInteger(result?.pageCount) || result.pageCount < 1) {
            error.value = 'Server tidak mengirim jumlah halaman yang valid.';
            return;
        }

        pageCount.value = result.pageCount;
    } catch {
        if (!request.signal.aborted) {
            error.value = 'Informasi buku gagal dimuat.';
        }
    } finally {
        if (!request.signal.aborted) {
            loadingMetadata.value = false;
        }
    }
}, { immediate: true });

watch([readerUrl, page, pageCount], async ([url, number, total], _previous, onCleanup) => {
    if (total === 0) {
        pageImage.value = '';
        loadingPage.value = false;
        return;
    }

    const request = new AbortController();
    let imageUrl = '';

    onCleanup(() => {
        request.abort();

        if (imageUrl) {
            URL.revokeObjectURL(imageUrl);
        }
    });

    pageImage.value = '';
    error.value = '';
    loadingPage.value = true;

    try {
        const response = await fetch(`${url}/pages/${number}`, {
            credentials: 'same-origin',
            cache: 'no-store',
            signal: request.signal
        });

        if (request.signal.aborted) {
            return;
        }

        if (!response.ok) {
            error.value = responseMessage(response.status);

            if (response.status === 401 || response.status === 403) {
                pageCount.value = 0;
            }

            return;
        }

        const image = await response.blob();

        if (request.signal.aborted) {
            return;
        }

        if (image.type !== 'image/png') {
            error.value = 'Server tidak mengirim gambar halaman yang valid.';
            return;
        }

        imageUrl = URL.createObjectURL(image);
        pageImage.value = imageUrl;
    } catch {
        if (!request.signal.aborted) {
            error.value = 'Gambar halaman gagal dimuat.';
        }
    } finally {
        if (!request.signal.aborted) {
            loadingPage.value = false;
        }
    }
}, { immediate: true });
</script>

<template>
    <section class="mt-4" aria-label="Pembaca e-book">
        <p v-if="loadingMetadata || loadingPage" role="status">
            Memuat halaman…
        </p>
        <p v-if="error" role="alert">{{ error }}</p>

        <img
            v-if="pageImage"
            :src="pageImage"
            :alt="`Halaman ${page} dari ${pageCount}`"
            class="mx-auto h-auto max-w-full"
        />

        <nav
            v-if="pageCount > 0"
            class="mt-4 flex flex-wrap items-center justify-center gap-3"
            aria-label="Navigasi halaman buku"
        >
            <Button
                type="button"
                label="Sebelumnya"
                :disabled="loadingPage || page <= 1"
                @click="page--"
            />
            <span>Halaman {{ page }} dari {{ pageCount }}</span>
            <Button
                type="button"
                label="Berikutnya"
                :disabled="loadingPage || page >= pageCount"
                @click="page++"
            />
        </nav>
    </section>
</template>
