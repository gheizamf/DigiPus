<script setup lang="ts">
import { computed, ref, watch } from 'vue';
import { RouterLink } from 'vue-router';
import Button from 'primevue/button';
import Dialog from 'primevue/dialog';
import Tag from 'primevue/tag';
import '@/assets/collection-pages.css';
import { books } from '@/data/books';
import { useDemoLibrary } from '@/composables/useDemoLibrary';

const {
    signedIn,
    currentMemberId,
    queueItems: serverQueue,
    libraryError,
    leaveQueue
} = useDemoLibrary();

const selectedBook = ref<{ id: string; title: string } | null>(null);
const showLeaveDialog = ref(false);
const feedback = ref('');

const queueItems = computed(() => serverQueue.value.map((item) => ({
    book: books.find((book) => book.id === item.bookId) ?? { id: item.bookId, title: item.title, author: '' },
    position: item.position,
    claimUntil: item.claimUntil
})));

const dateFormatter = new Intl.DateTimeFormat('id-ID', {
    dateStyle: 'long',
    timeStyle: 'short'
});

function formatDeadline(value: string): string {
    return dateFormatter.format(new Date(value));
}

function openLeaveDialog(id: string, title: string) {
    selectedBook.value = { id, title };
    showLeaveDialog.value = true;
}

async function confirmLeave() {
    const book = selectedBook.value;

    if (!book) {
        return;
    }

    feedback.value = await leaveQueue(book.id)
        ? `Kamu sudah keluar dari antrean “${book.title}”.`
        : `Antrean “${book.title}” sudah tidak aktif.`;

    showLeaveDialog.value = false;
    selectedBook.value = null;
}

watch(currentMemberId, () => {
    showLeaveDialog.value = false;
    selectedBook.value = null;
    feedback.value = '';
});

const ready = computed(() => queueItems.value
    .filter((item) => item.claimUntil)
    .sort((first, second) => (first.claimUntil ?? '').localeCompare(second.claimUntil ?? '')));
const waiting = computed(() => queueItems.value.filter((item) => !item.claimUntil));
</script>

<template>
    <section class="collection-page" aria-labelledby="queue-heading">
        <header class="collection-heading">
            <h1 id="queue-heading">Antrean Saya</h1>
            <p>Lihat posisi antrean dan batas waktu untuk mengambil giliran.</p>
        </header>

        <div v-if="!signedIn" class="collection-surface collection-empty">
            <h2>Masuk untuk melihat antrean</h2>
            <RouterLink :to="{ name: 'member-login' }" class="p-button">Masuk</RouterLink>
        </div>

        <template v-else>
            <p v-if="libraryError" role="alert">{{ libraryError }}</p>
            <p v-if="feedback" class="collection-surface m-0" role="status">{{ feedback }}</p>
            <div v-if="!queueItems.length" class="collection-surface collection-empty">
                <h2>Belum ada buku dalam antrean</h2>
                <p>Kamu bisa masuk antrean dari halaman detail buku yang sedang dipinjam anggota lain.</p>
                <RouterLink :to="{ name: 'catalog' }" class="p-button">Jelajahi katalog</RouterLink>
            </div>

            <section v-if="ready.length" class="collection-surface" aria-labelledby="queue-ready">
                <h2 id="queue-ready" class="mb-4">Giliranmu</h2>
                <ul class="collection-rows">
                    <li v-for="item in ready" :key="item.book.id" class="collection-row">
                        <div class="collection-row-main">
                            <h3>{{ item.book.title }}</h3>
                            <p>{{ item.book.author }}</p>
                            <p v-if="item.claimUntil" class="collection-meta">
                                <strong>Konfirmasi sebelum</strong>
                                <time :datetime="item.claimUntil">{{ formatDeadline(item.claimUntil) }}</time>
                            </p>
                        </div>
                        <div class="collection-actions">
                            <RouterLink :to="{ name: 'book-detail', params: { id: item.book.id } }" class="p-button p-button-sm">Ambil giliran</RouterLink>
                            <Button type="button" size="small" severity="secondary" text label="Keluar antrean"
                                :aria-label="'Keluar dari antrean ' + item.book.title" @click="openLeaveDialog(item.book.id, item.book.title)" />
                        </div>
                    </li>
                </ul>
            </section>

            <section v-if="waiting.length" class="collection-surface" aria-labelledby="queue-waiting">
                <h2 id="queue-waiting" class="mb-4">Menunggu giliran</h2>
                <ul class="collection-rows">
                    <li v-for="item in waiting" :key="item.book.id" class="collection-row">
                        <div class="collection-row-main">
                            <h3><RouterLink :to="{ name: 'book-detail', params: { id: item.book.id } }" class="underline">{{ item.book.title }}</RouterLink></h3>
                            <p>{{ item.book.author }}</p>
                        </div>
                        <div class="collection-actions">
                            <Tag severity="secondary" :value="'Posisi ' + item.position" />
                            <Button type="button" size="small" severity="secondary" outlined label="Keluar antrean"
                                :aria-label="'Keluar dari antrean ' + item.book.title" @click="openLeaveDialog(item.book.id, item.book.title)" />
                        </div>
                    </li>
                </ul>
            </section>
            <Dialog
                v-model:visible="showLeaveDialog"
                modal
                header="Keluar dari antrean?"
                :style="{ width: 'min(28rem, calc(100vw - 2rem))' }"
            >
                <p v-if="selectedBook">
                    Jika keluar dari antrean <strong>{{ selectedBook.title }}</strong>,
                    kamu kehilangan posisi untuk buku ini.
                </p>

                <template #footer>
                    <Button
                        type="button"
                        label="Batal"
                        severity="secondary"
                        outlined
                        autofocus
                        @click="showLeaveDialog = false"
                    />
                    <Button
                        type="button"
                        label="Ya, keluar"
                        severity="danger"
                        @click="confirmLeave"
                    />
                </template>
            </Dialog>
        </template>
    </section>
</template>
