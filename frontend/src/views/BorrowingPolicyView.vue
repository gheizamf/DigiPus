<script setup lang="ts">
import { computed, ref, watch } from 'vue';
import { RouterLink } from 'vue-router';
import Button from 'primevue/button';
import InputNumber from 'primevue/inputnumber';
import Message from 'primevue/message';
import { useDemoAuth } from '@/composables/useDemoAuth';
import { useDemoLibrary } from '@/composables/useDemoLibrary';
import '@/assets/collection-pages.css';

const { isStaff } = useDemoAuth();
const { borrowingPolicy, updateBorrowingPolicy, libraryError, libraryLoading } = useDemoLibrary();
const durationDays = ref<number | null>(borrowingPolicy.value.durationDays);
const alternateDays = ref<number | null>(borrowingPolicy.value.durationOptions[1] ?? null);
const maxBooks = ref<number | null>(borrowingPolicy.value.maxBooks);
const saved = ref(false);
const error = ref('');

const changed = computed(() => borrowingPolicy.value.maxBooks > 0 && (
    durationDays.value !== borrowingPolicy.value.durationDays ||
    alternateDays.value !== (borrowingPolicy.value.durationOptions[1] ?? null) ||
    maxBooks.value !== borrowingPolicy.value.maxBooks
));

function resetDraft() {
    durationDays.value = borrowingPolicy.value.durationDays;
    alternateDays.value = borrowingPolicy.value.durationOptions[1] ?? null;
    maxBooks.value = borrowingPolicy.value.maxBooks;
    error.value = '';
    saved.value = false;
}

watch(borrowingPolicy, (value, previous) => {
    if (value.maxBooks > 0 && previous.maxBooks === 0) resetDraft();
});
const saving = ref(false);

async function savePolicy() {
    if (!isStaff.value || !changed.value || saving.value) return;
    saved.value = false;
    error.value = '';

    if (durationDays.value === null || maxBooks.value === null) {
        error.value = 'Isi durasi utama dan batas pinjaman.';
        return;
    }
    saving.value = true;
    try {
        if (!await updateBorrowingPolicy(durationDays.value, maxBooks.value, alternateDays.value ?? undefined)) {
            error.value = libraryError.value || 'Kebijakan gagal disimpan.';
            return;
        }
        resetDraft();
        saved.value = true;
    } finally {
        saving.value = false;
    }
}
</script>

<template>
    <section v-if="isStaff" class="collection-page" aria-labelledby="policy-heading">
        <header class="collection-heading">
            <RouterLink :to="{ name: 'staff-collection' }" class="inline-block underline mb-3">
                <i class="pi pi-arrow-left mr-1" aria-hidden="true"></i> Kelola Koleksi
            </RouterLink>
            <h1 id="policy-heading">Kebijakan Peminjaman</h1>
        </header>

        <p v-if="libraryLoading && !borrowingPolicy.maxBooks" role="status">Memuat kebijakan…</p>
        <p v-if="libraryError && !borrowingPolicy.maxBooks" role="alert">{{ libraryError }}</p>
        <div v-if="borrowingPolicy.maxBooks" class="policy-layout">
            <form class="collection-surface policy-form" novalidate @submit.prevent="savePolicy">
                <h2>Ubah kebijakan</h2>

                <div class="collection-filters">
                    <div class="collection-filter">
                        <label for="loan-duration">Durasi utama (hari)</label>
                        <InputNumber input-id="loan-duration" v-model="durationDays" :min="1" :max="365" :use-grouping="false" fluid />
                    </div>
                    <div class="collection-filter">
                        <label for="loan-alternate">Durasi alternatif (opsional)</label>
                        <InputNumber input-id="loan-alternate" v-model="alternateDays" :min="1" :max="365" :use-grouping="false" placeholder="Hari" fluid />
                    </div>
                </div>

                <div class="collection-filter">
                    <label for="loan-limit">Maksimal pinjaman aktif per anggota</label>
                    <InputNumber input-id="loan-limit" v-model="maxBooks" :min="1" :use-grouping="false" fluid />
                </div>

                <Message v-if="error" severity="error" :closable="false">{{ error }}</Message>
                <Message v-if="saved && !changed" severity="success" :closable="false" role="status">Kebijakan berhasil disimpan.</Message>

                <div class="collection-actions">
                    <Button type="submit" label="Simpan kebijakan" :disabled="!changed" :loading="saving" />
                    <Button v-if="changed" type="button" label="Batalkan perubahan" severity="secondary" outlined @click="resetDraft" />
                </div>
            </form>

            <aside class="collection-surface policy-summary" aria-labelledby="current-policy">
                <h2 id="current-policy">Kebijakan yang berlaku</h2>
                <dl>
                    <div><dt>Pilihan durasi</dt><dd>{{ borrowingPolicy.durationOptions.join(' atau ') }} hari</dd></div>
                    <div><dt>Batas per anggota</dt><dd>{{ borrowingPolicy.maxBooks }} buku aktif</dd></div>
                </dl>
                <p>Durasi baru berlaku untuk pinjaman baru. Jatuh tempo pinjaman yang berjalan tetap sama.</p>
            </aside>
        </div>
    </section>
</template>

<style scoped>
.policy-layout { display: grid; grid-template-columns: minmax(0, 1.6fr) minmax(0, 1fr); gap: 1rem; align-items: start; }
.policy-form { display: grid; gap: 1.25rem; }
.policy-summary dl { display: grid; gap: 1rem; margin-block: 1rem; }
.policy-summary dd { margin: .25rem 0 0; font-weight: 650; }
.policy-summary p { margin: 0; color: var(--text-color-secondary); }
@media (max-width: 52rem) { .policy-layout { grid-template-columns: minmax(0, 1fr); } }
</style>
