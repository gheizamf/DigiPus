<script setup lang="ts">
import { computed, onMounted, onUnmounted, ref } from 'vue';
import { useDemoAuth } from '@/composables/useDemoAuth';

import { RouterLink } from 'vue-router';
import Button from 'primevue/button';
import Dialog from 'primevue/dialog';
import Tag from 'primevue/tag';
import InputText from 'primevue/inputtext';
import Select from 'primevue/select';
import Message from 'primevue/message';
import '@/assets/collection-pages.css';
import { rememberCatalogBook, removeBook } from '@/data/books';
import { ApiError, archiveStaffBook, fetchStaffBooks } from '@/service/digipusApi';
import type { Book } from '@/data/books';
import { useDemoLibrary } from '@/composables/useDemoLibrary';
import StaffPdfUpload from '@/components/StaffPdfUpload.vue';
import BookCover from '@/components/BookCover.vue';
import StaffCoverUpload from '@/components/StaffCoverUpload.vue';
import StaffBookEditor from '@/components/StaffBookEditor.vue';

const coverBook = ref<Book>();
const showCover = ref(false);
const coverBusy = ref(false);

function openCover(book: Readonly<Book>) {
    clearMessages();
    coverBook.value = { ...book };
    showCover.value = true;
}

function finishCover() {
    const title = coverBook.value?.title;
    showCover.value = false;
    if (title) successMessage.value = 'Cover “' + title + '” berhasil disimpan.';
    void loadCollection();
}

const { isStaff } = useDemoAuth();
const { getBookQueueState } = useDemoLibrary();
const books = ref<Book[]>([]);
const loadingCollection = ref(false);
const listError = ref('');
const mutationBusy = ref(false);
let listRequest: AbortController | undefined;

function describeError(cause: unknown): string {
    if (cause instanceof ApiError && cause.status === 401) return 'Sesi petugas berakhir. Masuk kembali.';
    if (cause instanceof ApiError && cause.status === 403) return 'Server menolak tindakan ini. Periksa sesi petugas.';
    if (cause instanceof ApiError && cause.status === 404) return 'Data atau API koleksi tidak ditemukan. Pastikan backend versi lengkap berjalan.';
    return cause instanceof Error ? cause.message : 'Permintaan gagal.';
}

async function loadCollection() {
    listRequest?.abort();
    const request = new AbortController();
    listRequest = request;
    loadingCollection.value = true;
    listError.value = '';

    try {
        const result = await fetchStaffBooks(request.signal);
        if (request.signal.aborted) return;
        books.value = result;
        result.forEach(rememberCatalogBook);
    } catch (cause) {
        if (!request.signal.aborted) listError.value = describeError(cause);
    } finally {
        if (!request.signal.aborted) loadingCollection.value = false;
    }
}

onMounted(loadCollection);
onUnmounted(() => listRequest?.abort());

const showForm = ref(false);
const editingBook = ref<Book>();
const editorBusy = ref(false);
const uploadBook = ref<{ id: string; title: string } | null>(null);
const showUpload = ref(false);
const uploadBusy = ref(false);

function openUpload(book: Readonly<Book>) {
    clearMessages();
    uploadBook.value = { id: book.id, title: book.title };
    showUpload.value = true;
}

function finishUpload() {
    const title = uploadBook.value?.title;
    showUpload.value = false;
    if (title) successMessage.value = 'PDF untuk “' + title + '” berhasil dipasang.';
    void loadCollection();
}
const selectedForDeletion = ref<{ id: string; title: string } | null>(null);
const showDeleteDialog = ref(false);

const actionError = ref('');
const successMessage = ref('');

function deletionBlockReason(bookId: string): string {
    const queue = getBookQueueState(bookId);

    if (queue.activeCount > 0) {
        return 'Buku ini masih memiliki pinjaman aktif.';
    }

    if (queue.count > 0) {
        return 'Buku ini masih memiliki antrean.';
    }

    return '';
}

const deleteBlockReason = computed(() =>
    selectedForDeletion.value
        ? deletionBlockReason(selectedForDeletion.value.id)
        : ''
);

function clearMessages() {
    actionError.value = '';
    successMessage.value = '';
}

function openCreateForm() {
    clearMessages();
    editingBook.value = undefined;
    showForm.value = true;
}

function openEditForm(book: Readonly<Book>) {
    clearMessages();
    editingBook.value = { ...book };
    showForm.value = true;
}

function finishEditor(title: string) {
    showForm.value = false;
    successMessage.value = '“' + title + '” berhasil disimpan.';
    void loadCollection();
}

function closeDeleteDialog() {
    showDeleteDialog.value = false;
    selectedForDeletion.value = null;
}

function openDeleteDialog(book: Readonly<Book>) {
    clearMessages();
    selectedForDeletion.value = { id: book.id, title: book.title };
    showDeleteDialog.value = true;
}

async function confirmDelete() {
    const book = selectedForDeletion.value;

    if (!isStaff.value || !book || mutationBusy.value) {
        return;
    }

    const blockReason = deletionBlockReason(book.id);

    if (blockReason) {
        actionError.value = blockReason;
        return;
    }

    mutationBusy.value = true;
    actionError.value = '';

    try {
        await archiveStaffBook(book.id);
        books.value = books.value.filter((item) => item.id !== book.id);
        removeBook(book.id);

        closeDeleteDialog();
        successMessage.value = '“' + book.title + '” berhasil diarsipkan dari katalog server.';
    } catch (cause) {
        actionError.value = describeError(cause);
        closeDeleteDialog();
    } finally {
        mutationBusy.value = false;
    }
}

const search = ref('');
const availabilityFilter = ref<'all' | 'available' | 'unavailable'>('all');
const pdfFilter = ref<'all' | 'ready' | 'missing'>('all');
const pdfOptions = [
    { label: 'Semua PDF', value: 'all' },
    { label: 'Sudah ada PDF', value: 'ready' },
    { label: 'Belum ada PDF', value: 'missing' }
];
const hasFilters = computed(() => Boolean(search.value.trim()) || availabilityFilter.value !== 'all' || pdfFilter.value !== 'all');
const availabilityOptions = [
    { label: 'Semua status', value: 'all' },
    { label: 'Tersedia', value: 'available' },
    { label: 'Tidak tersedia', value: 'unavailable' }
];
const filteredBooks = computed(() => {
    const query = search.value.trim().toLowerCase();
    return books.value.filter((book) =>
        (availabilityFilter.value === 'all' || (availabilityFilter.value === 'available') === book.available) &&
        (pdfFilter.value === 'all' || (pdfFilter.value === 'ready') === Boolean(book.pdfPages)) &&
        [book.title, book.author, book.category, book.isbn ?? ''].some((value) => value.toLowerCase().includes(query))
    );
});

function resetFilters() {
    search.value = '';
    availabilityFilter.value = 'all';
    pdfFilter.value = 'all';
}
</script>

<template>
    <section v-if="isStaff" class="collection-page" aria-labelledby="staff-collection-heading">
        <header class="collection-layout-row">
            <div class="collection-heading">
                <h1 id="staff-collection-heading">Kelola Koleksi</h1>
                <p>Atur eksemplar, cover, dan PDF yang bisa dibaca anggota.</p>
            </div>
            <Button type="button" label="Tambah e-book" icon="pi pi-plus" :disabled="loadingCollection || mutationBusy" @click="openCreateForm" />
        </header>

        <Message v-if="successMessage" severity="success" :closable="false" role="status">{{ successMessage }}</Message>
        <Message v-if="actionError" severity="error" :closable="false">{{ actionError }}</Message>

        <section class="collection-surface" aria-label="Daftar koleksi">
            <div class="staff-collection-filters">
                <div class="collection-filter">
                    <label for="staff-collection-search">Cari koleksi</label>
                    <InputText id="staff-collection-search" v-model="search" type="search" placeholder="Judul, penulis, kategori, atau ISBN" />
                </div>
                <div class="collection-filter">
                    <label for="staff-availability">Peminjaman</label>
                    <Select input-id="staff-availability" v-model="availabilityFilter" :options="availabilityOptions" option-label="label" option-value="value" />
                </div>
                <div class="collection-filter">
                    <label for="staff-pdf-filter">File PDF</label>
                    <Select input-id="staff-pdf-filter" v-model="pdfFilter" :options="pdfOptions" option-label="label" option-value="value" />
                </div>
            </div>
            <div class="collection-layout-row my-3">
                <p class="m-0" role="status">{{ filteredBooks.length }} dari {{ books.length }} buku</p>
                <Button v-if="hasFilters" type="button" size="small" severity="secondary" text label="Reset filter" @click="resetFilters" />
            </div>

            <p v-if="loadingCollection" role="status">Memuat koleksi dari PostgreSQL…</p>
            <div v-else-if="listError" class="collection-empty">
                <p role="alert">{{ listError }}</p>
                <Button type="button" label="Muat ulang koleksi" @click="loadCollection" />
            </div>
            <div v-else-if="!filteredBooks.length" class="collection-empty">
                <h2>{{ books.length ? 'Tidak ada buku yang cocok' : 'Koleksi masih kosong' }}</h2>
                <p>{{ books.length ? 'Ubah kata kunci atau filter untuk melihat hasil lain.' : 'Tambahkan e-book pertama agar muncul di katalog.' }}</p>
                <Button v-if="books.length" type="button" label="Reset filter" outlined @click="resetFilters" />
                <Button v-else type="button" label="Tambah e-book" icon="pi pi-plus" @click="openCreateForm" />
            </div>

            <ul v-else class="collection-rows" aria-label="Hasil pencarian koleksi">
                <li v-for="book in filteredBooks" :key="book.id" class="staff-book-row">
                    <BookCover :book="book" class="staff-book-cover" />
                    <div class="staff-book-main">
                        <h3 class="staff-book-title">
                            <RouterLink :to="{ name: 'book-detail', params: { id: book.id } }" class="underline">{{ book.title }}</RouterLink>
                        </h3>
                        <p>{{ book.author }} · {{ book.category }}</p>
                        <p>{{ book.copies }} eksemplar<template v-if="book.isbn"> · ISBN {{ book.isbn }}</template></p>
                        <div class="mt-2 flex flex-wrap gap-2">
                            <Tag :severity="book.pdfPages ? 'success' : 'warn'"
                                :value="book.pdfPages ? 'PDF · ' + book.pdfPages + ' halaman' : 'Belum ada PDF'" />
                            <Tag :severity="book.available ? 'secondary' : 'warn'"
                                :value="book.available ? 'Peminjaman aktif' : 'Peminjaman nonaktif'" />
                        </div>
                    </div>
                    <div class="collection-actions staff-book-actions">
                        <Button type="button" size="small" :severity="book.pdfPages ? 'secondary' : undefined"
                            :outlined="Boolean(book.pdfPages)" icon="pi pi-upload"
                            :label="book.pdfPages ? 'Ganti PDF' : 'Pasang PDF'"
                            :aria-label="(book.pdfPages ? 'Ganti PDF ' : 'Pasang PDF ') + book.title"
                            @click="openUpload(book)" />
                        <Button type="button" size="small" severity="secondary" outlined icon="pi pi-image"
                            :label="book.hasCover ? 'Ganti cover' : 'Pasang cover'"
                            :aria-label="'Kelola cover ' + book.title" @click="openCover(book)" />
                        <Button type="button" size="small" label="Ubah" severity="secondary" outlined :aria-label="'Ubah ' + book.title" @click="openEditForm(book)" />
                        <Button type="button" size="small" label="Hapus" severity="danger" text :aria-label="'Hapus ' + book.title" @click="openDeleteDialog(book)" />
                    </div>
                </li>
            </ul>
        </section>

        <Dialog v-model:visible="showCover" modal :header="coverBook ? 'Cover · ' + coverBook.title : 'Kelola cover'"
                :style="{ width: 'min(34rem, calc(100vw - 2rem))' }" :closable="!coverBusy" :close-on-escape="!coverBusy"
                @hide="coverBook = undefined">
            <template v-if="coverBook">
                <div v-if="coverBook.hasCover" class="mb-4 flex items-center gap-3">
                    <BookCover :book="coverBook" class="staff-book-cover w-14" />
                    <p class="m-0 text-sm">Cover saat ini</p>
                </div>
                <StaffCoverUpload :key="coverBook.id" :book-id="coverBook.id"
                    @busy="coverBusy = $event" @saved="finishCover" @cancel="showCover = false" />
            </template>
        </Dialog>

        <Dialog v-model:visible="showUpload" modal :header="uploadBook ? 'PDF untuk ' + uploadBook.title : 'PDF e-book'"
                :style="{ width: 'min(34rem, calc(100vw - 2rem))' }" :closable="!uploadBusy" :close-on-escape="!uploadBusy"
                @hide="uploadBook = null">
            <StaffPdfUpload v-if="uploadBook" :key="uploadBook.id" :book-id="uploadBook.id"
                           @busy="uploadBusy = $event" @uploaded="finishUpload" />
        </Dialog>

        <Dialog v-model:visible="showForm" modal :closable="!editorBusy" :close-on-escape="!editorBusy"
                :header="editingBook ? 'Ubah e-book' : 'Tambah e-book'"
                :style="{ width: 'min(62rem, calc(100vw - 2rem))' }" @hide="editingBook = undefined">
            <StaffBookEditor v-if="showForm" :key="editingBook?.id ?? 'new'" :book="editingBook"
                @busy="editorBusy = $event" @changed="loadCollection" @saved="finishEditor" @cancel="showForm = false" />
        </Dialog>
        <Dialog
            v-model:visible="showDeleteDialog" :closable="!mutationBusy" :close-on-escape="!mutationBusy"
            modal
            header="Hapus e-book?"
            :style="{ width: 'min(28rem, calc(100vw - 2rem))' }"
        >
            <template v-if="selectedForDeletion">
                <p>
                    Hapus <strong>{{ selectedForDeletion.title }}</strong> dari koleksi?
                </p>
                <p v-if="deleteBlockReason" class="mt-2" role="status">
                    {{ deleteBlockReason }}
                </p>
                <p v-else class="mt-2">
                    Buku akan hilang dari katalog dan tindakan ini tidak bisa dibatalkan.
                </p>
            </template>

            <template #footer>
                <Button
                    type="button"
                    label="Batal"
                    severity="secondary"
                    outlined
                    autofocus
                    @click="closeDeleteDialog"
                />
                <Button
                    type="button"
                    label="Ya, hapus"
                    severity="danger"
                    :disabled="mutationBusy || !selectedForDeletion || Boolean(deleteBlockReason)" :loading="mutationBusy"
                    @click="confirmDelete"
                />
            </template>
        </Dialog>
    </section>
</template>
<style scoped>
.staff-collection-filters { display: grid; grid-template-columns: repeat(auto-fit, minmax(min(100%, 11rem), 1fr)); gap: .75rem; }
@media (min-width: 65rem) { .staff-collection-filters { grid-template-columns: minmax(0, 2fr) repeat(2, minmax(0, 1fr)); } }
.staff-book-main { display: grid; min-width: 0; gap: .2rem; overflow-wrap: anywhere; }
.staff-book-main p { margin: 0; color: var(--text-color-secondary); font-size: .875rem; }
.staff-book-title { margin: 0; font-size: 1.125rem; line-height: 1.4; font-weight: 650; }
.staff-book-row { display: grid; grid-template-columns: 3.5rem minmax(0, 1fr); align-items: start; gap: .875rem; padding-block: 1rem; border-block-end: 1px solid var(--surface-border); }
.staff-book-cover { height: 4.75rem; }
.staff-book-actions { grid-column: 2; }
@media (min-width: 76rem) { .staff-collection-filters { display: grid; grid-template-columns: repeat(auto-fit, minmax(min(100%, 11rem), 1fr)); gap: .75rem; }
@media (min-width: 65rem) { .staff-collection-filters { grid-template-columns: minmax(0, 2fr) repeat(2, minmax(0, 1fr)); } }
.staff-book-main { display: grid; min-width: 0; gap: .2rem; overflow-wrap: anywhere; }
.staff-book-main p { margin: 0; color: var(--text-color-secondary); font-size: .875rem; }
.staff-book-title { margin: 0; font-size: 1.125rem; line-height: 1.4; font-weight: 650; }
.staff-book-row { grid-template-columns: 3.5rem minmax(12rem, 1fr) minmax(12rem, auto); } .staff-book-actions { grid-column: auto; justify-content: end; } }
</style>
