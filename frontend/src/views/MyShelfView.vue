<script setup lang="ts">
import { computed, ref, watch } from 'vue';
import { RouterLink } from 'vue-router';
import Button from 'primevue/button';
import Tabs from 'primevue/tabs';
import TabList from 'primevue/tablist';
import Tab from 'primevue/tab';
import TabPanels from 'primevue/tabpanels';
import TabPanel from 'primevue/tabpanel';
import '@/assets/collection-pages.css';
import Dialog from 'primevue/dialog';
import Tag from 'primevue/tag';
import { books } from '@/data/books';
import { useSavedBooks } from '@/composables/useSavedBooks';

import { useDemoLibrary } from '@/composables/useDemoLibrary';

const { savedBooks, savedError, toggleSaved } = useSavedBooks();

const {
    signedIn,
    loans,
    loanHistory,
    watchBookStock,
    libraryError,
    extensionFee,
    returnBook,
    getExtensionEligibility,
    confirmDemoExtensionPayment
} = useDemoLibrary();

const activeIds = computed(() => loans.value.map((item) => item.bookId).join(','));
watch(activeIds, (_, __, onCleanup) => {
    const remove = loans.value.map((item) => watchBookStock(item.bookId));
    onCleanup(() => remove.forEach((stop) => stop()));
}, { immediate: true });

const returnSelection = ref<{ bookId: string; title: string } | null>(null);
const extensionSelection = ref<{ loanId: number; title: string } | null>(null);
const showReturnDialog = ref(false);
const showExtensionDialog = ref(false);
const feedback = ref('');
const activeTab = ref('active');
const historyFilter = ref<'all' | 'Dikembalikan' | 'Kedaluwarsa'>('all');

const borrowedBooks = computed(() =>
    loans.value.flatMap((loan) => {
        const book = books.find((item) => item.id === loan.bookId) ??
            { id: loan.bookId, title: loan.title, author: '' };

        return [{
            loanId: loan.id,
            book,
            dueAt: loan.dueAt,
            eligibility: getExtensionEligibility(loan.id)
        }];
    })
);

const historyItems = computed(() =>
    loanHistory.value.map((loan) => ({
        ...loan,
        book: books.find((item) => item.id === loan.bookId)
    }))
);

const filteredHistory = computed(() => historyItems.value.filter(
    (item) => historyFilter.value === 'all' || item.status === historyFilter.value
));

const selectedExtension = computed(() =>
    extensionSelection.value
        ? getExtensionEligibility(extensionSelection.value.loanId)
        : null
);

const dateFormatter = new Intl.DateTimeFormat('id-ID', {
    dateStyle: 'long',
    timeStyle: 'short'
});

const feeFormatter = new Intl.NumberFormat('id-ID', {
    style: 'currency',
    currency: 'IDR',
    maximumFractionDigits: 0
});
const formattedFee = computed(() => feeFormatter.format(extensionFee.value));

function formatDateTime(value: string): string {
    return dateFormatter.format(new Date(value));
}

function openReturnDialog(bookId: string, title: string) {
    returnSelection.value = { bookId, title };
    showReturnDialog.value = true;
}

async function confirmReturn() {
    const selection = returnSelection.value;

    if (!selection) {
        return;
    }

    feedback.value = await returnBook(selection.bookId)
        ? `Buku “${selection.title}” berhasil dikembalikan.`
        : `Pinjaman “${selection.title}” sudah berakhir. Lihat Riwayat Pinjaman.`;

    showReturnDialog.value = false;
    returnSelection.value = null;
}

function openExtensionDialog(loanId: number, title: string) {
    extensionSelection.value = { loanId, title };
    showExtensionDialog.value = true;
}

async function payForExtension() {
    const selection = extensionSelection.value;

    if (!selection) {
        return;
    }

    const result = await confirmDemoExtensionPayment(selection.loanId);

    feedback.value = result.allowed
        ? `Pembayaran demo berhasil. Jatuh tempo baru “${selection.title}” adalah ${formatDateTime(result.dueAt)}.`
        : result.reason;

    showExtensionDialog.value = false;
    extensionSelection.value = null;
}
async function removeSaved(id: string) {
    if (await toggleSaved(id) === false) feedback.value = 'Buku dihapus dari daftar tersimpan.';
}
</script>

<template>
    <section class="collection-page" aria-labelledby="shelf-heading">
        <header class="collection-heading">
            <h1 id="shelf-heading">Rak Saya</h1>
            <p>Lanjutkan membaca, buka simpanan, atau periksa riwayat pinjamanmu.</p>
        </header>

        <div v-if="!signedIn" class="collection-surface collection-empty">
            <h2>Masuk untuk membuka rak</h2>
            <RouterLink :to="{ name: 'member-login' }" class="p-button">Masuk</RouterLink>
        </div>

        <template v-else>
            <p v-if="libraryError || savedError" role="alert">{{ libraryError || savedError }}</p>
            <p v-if="feedback" class="collection-surface m-0" role="status">{{ feedback }}</p>
            <Tabs v-model:value="activeTab" class="collection-surface">
                <TabList>
                    <Tab value="active">Pinjaman Aktif ({{ borrowedBooks.length }})</Tab>
                    <Tab value="saved">Buku Tersimpan ({{ savedBooks.length }})</Tab>
                    <Tab value="history">Riwayat Pinjaman ({{ historyItems.length }})</Tab>
                </TabList>

                <TabPanels>
                    <TabPanel value="active">
                        <div v-if="!borrowedBooks.length" class="collection-empty">
                            <h2>Belum ada pinjaman aktif</h2>
                            <RouterLink :to="{ name: 'catalog' }" class="p-button">Jelajahi katalog</RouterLink>
                        </div>
                        <ul v-else class="collection-rows" aria-label="Pinjaman aktif">
                            <li v-for="item in borrowedBooks" :key="item.loanId" class="collection-row">
                                <div class="collection-row-main">
                                    <h3>
                                        <RouterLink :to="{ name: 'book-detail', params: { id: item.book.id } }" class="underline">
                                            {{ item.book.title }}
                                        </RouterLink>
                                    </h3>
                                    <p>{{ item.book.author }}</p>
                                    <p class="collection-meta"><strong>Jatuh tempo:</strong> <time :datetime="item.dueAt">{{ formatDateTime(item.dueAt) }}</time></p>
                                    <p v-if="!item.eligibility.allowed">{{ item.eligibility.reason }}</p>
                                </div>
                                <div class="collection-actions">
                                    <RouterLink :to="{ name: 'book-reader', params: { id: item.book.id } }" class="p-button p-button-sm">Baca buku</RouterLink>
                                    <Button type="button" size="small" severity="secondary" outlined label="Perpanjang"
                                        :disabled="!item.eligibility.allowed" :aria-label="'Perpanjang ' + item.book.title"
                                        @click="openExtensionDialog(item.loanId, item.book.title)" />
                                    <Button type="button" size="small" severity="secondary" text label="Kembalikan"
                                        :aria-label="'Kembalikan ' + item.book.title" @click="openReturnDialog(item.book.id, item.book.title)" />
                                </div>
                            </li>
                        </ul>
                    </TabPanel>

                    <TabPanel value="saved">
                        <div v-if="!savedBooks.length" class="collection-empty">
                            <h2>Belum ada buku tersimpan</h2>
                            <p>Pilih Simpan ke rak di halaman detail buku.</p>
                            <RouterLink :to="{ name: 'catalog' }" class="p-button">Jelajahi katalog</RouterLink>
                        </div>
                        <ul v-else class="collection-rows" aria-label="Buku tersimpan">
                            <li v-for="book in savedBooks" :key="book.id" class="collection-row">
                                <div class="collection-row-main">
                                    <h3><RouterLink :to="{ name: 'book-detail', params: { id: book.id } }" class="underline">{{ book.title }}</RouterLink></h3>
                                    <p>{{ book.author }} · {{ book.category }}</p>
                                </div>
                                <Button type="button" size="small" severity="secondary" outlined label="Hapus simpanan"
                                    :aria-label="'Hapus simpanan ' + book.title"
                                    @click="removeSaved(book.id)" />
                            </li>
                        </ul>
                    </TabPanel>

                    <TabPanel value="history">
                        <div v-if="!historyItems.length" class="collection-empty">
                            <h2>Belum ada riwayat pinjaman</h2>
                            <p>Buku yang dikembalikan atau kedaluwarsa akan muncul di sini.</p>
                        </div>
                        <template v-else>
            <p v-if="libraryError || savedError" role="alert">{{ libraryError || savedError }}</p>
                            <div class="collection-layout-row mb-4">
                                <div class="collection-filter">
                                    <label for="history-status">Status pinjaman</label>
                                    <select id="history-status" v-model="historyFilter" class="rounded border p-2">
                                        <option value="all">Semua status</option>
                                        <option value="Dikembalikan">Dikembalikan</option>
                                        <option value="Kedaluwarsa">Kedaluwarsa</option>
                                    </select>
                                </div>
                            </div>
                            <p v-if="!filteredHistory.length" role="status">Tidak ada pinjaman dengan status ini.</p>
                            <ul v-else class="collection-rows" aria-label="Riwayat pinjaman">
                                <li v-for="item in filteredHistory" :key="item.id" class="collection-row">
                                    <div class="collection-row-main">
                                        <h3>
                                            <RouterLink v-if="item.book" :to="{ name: 'book-detail', params: { id: item.book.id } }" class="underline">
                                                {{ item.book.title }}
                                            </RouterLink>
                                            <span v-else>Buku sudah tidak ada di katalog</span>
                                        </h3>
                                        <p class="collection-meta">Berakhir <time :datetime="item.endedAt">{{ formatDateTime(item.endedAt) }}</time></p>
                                    </div>
                                    <Tag :severity="item.status === 'Kedaluwarsa' ? 'warn' : 'success'" :value="item.status" />
                                </li>
                            </ul>
                        </template>
                    </TabPanel>
                </TabPanels>
            </Tabs>

        <Dialog
            v-model:visible="showExtensionDialog"
            modal
            header="Perpanjang Pinjaman"
             :style="{ width: 'min(28rem, calc(100vw - 2rem))' }"
        >
            <p v-if="extensionSelection">
                Buku <strong>{{ extensionSelection.title }}</strong>
            </p>

            <template v-if="selectedExtension?.allowed">
                <p class="mt-2"><strong>Tambahan durasi:</strong> 1 hari</p>
                <p>
                    <strong>Jatuh tempo baru:</strong>
                    <time :datetime="selectedExtension.dueAt">
                        {{ formatDateTime(selectedExtension.dueAt) }}
                    </time>
                </p>
                <p><strong>Biaya simulasi:</strong> {{ formattedFee }}</p>
            </template>

            <p v-else-if="selectedExtension" class="mt-2" role="status">
                {{ selectedExtension.reason }}
            </p>

            <template #footer>
                <Button
                    type="button"
                    label="Batal"
                    severity="secondary"
                    outlined
                    autofocus
                    @click="showExtensionDialog = false"
                />
                <Button
                    type="button"
                    label="Simulasikan bayar"
                    :disabled="!selectedExtension?.allowed"
                    @click="payForExtension"
                />
            </template>
        </Dialog>

        <Dialog
            v-model:visible="showReturnDialog"
            modal
            header="Konfirmasi pengembalian"
             :style="{ width: 'min(28rem, calc(100vw - 2rem))' }"
        >
            <p v-if="returnSelection">
                Kembalikan buku <strong>{{ returnSelection.title }}</strong>?
            </p>

            <template #footer>
                <Button
                    type="button"
                    label="Batal"
                    severity="secondary"
                    outlined
                    autofocus
                    @click="showReturnDialog = false"
                />
                <Button
                    type="button"
                    label="Ya, kembalikan"
                    severity="danger"
                    @click="confirmReturn"
                />
            </template>
        </Dialog>
        </template>
    </section>
</template>
