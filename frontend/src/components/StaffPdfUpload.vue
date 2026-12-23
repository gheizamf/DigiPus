<script setup lang="ts">
import { ref } from 'vue';
import Button from 'primevue/button';
import Message from 'primevue/message';
import { ApiError, uploadStaffPdf } from '@/service/digipusApi';

const props = defineProps<{ bookId: string }>();
const emit = defineEmits<{ uploaded: []; busy: [value: boolean] }>();
const file = ref<File>();
const filePicker = ref<HTMLInputElement>();
const uploading = ref(false);
const error = ref('');
const maxBytes = 20 * 1024 * 1024;
const fileSize = new Intl.NumberFormat('id-ID', { maximumFractionDigits: 1 });

function select(event: Event) {
    const input = event.target as HTMLInputElement;
    const selected = input.files?.[0];
    error.value = '';
    file.value = undefined;
    if (!selected) return;
    if (!/\.pdf$/i.test(selected.name) || selected.size < 1 || selected.size > maxBytes) {
        input.value = '';
        error.value = 'Pilih file PDF yang tidak kosong dan berukuran maksimal 20 MB.';
        return;
    }
    file.value = selected;
    input.value = '';
}

function clearSelection() {
    file.value = undefined;
    error.value = '';
    if (filePicker.value) filePicker.value.value = '';
}

async function upload() {
    if (!file.value || uploading.value) return;
    uploading.value = true;
    emit('busy', true);
    error.value = '';
    try {
        await uploadStaffPdf(props.bookId, file.value);
        emit('uploaded');
    } catch (cause) {
        if (cause instanceof ApiError) {
            if (cause.status === 401 || cause.status === 403) error.value = 'Sesi unggah ditolak. Muat ulang halaman dan masuk kembali sebagai petugas jika diminta.';
            else if (cause.status === 404) error.value = 'Buku atau API unggah PDF tidak ditemukan. Periksa versi backend yang berjalan.';
            else if (cause.status === 413) error.value = 'Ukuran PDF melebihi batas server.';
            else error.value = cause.message;
        } else {
            error.value = 'PDF belum tersimpan. Coba unggah kembali.';
        }
    } finally {
        uploading.value = false;
        emit('busy', false);
    }
}
</script>

<template>
    <form class="grid gap-4" @submit.prevent="upload">
        <div class="grid gap-2">
            <span class="font-semibold">File e-book</span>
            <input ref="filePicker" type="file" accept=".pdf,application/pdf" hidden
                :disabled="uploading" @change="select" />
            <Button type="button" :label="file ? 'Ganti pilihan PDF' : 'Pilih file PDF'" icon="pi pi-folder-open"
                outlined :disabled="uploading" aria-describedby="staff-pdf-hint" class="justify-self-start"
                @click="filePicker?.click()" />
            <small id="staff-pdf-hint">PDF tanpa kata sandi, maksimal 20 MB dan 500 halaman.</small>
            <p v-if="!file" class="m-0 text-sm" role="status">Belum ada file dipilih.</p>
        </div>

        <div v-if="file" class="flex flex-wrap items-center justify-between gap-2 rounded border border-surface p-3">
            <p class="m-0 min-w-0 wrap-anywhere" role="status">{{ file.name }} · {{ fileSize.format(file.size / 1048576) }} MB</p>
            <Button type="button" label="Batalkan pilihan" size="small" severity="secondary" text
                :disabled="uploading" @click="clearSelection" />
        </div>
        <Message v-if="error" severity="error" :closable="false">{{ error }}</Message>
        <Button type="submit" :label="uploading ? 'Mengunggah…' : 'Unggah PDF'" icon="pi pi-upload"
            :disabled="!file || uploading" :loading="uploading" class="justify-self-start" />
    </form>
</template>
