<script setup lang="ts">
import { onUnmounted, ref } from 'vue';
import Button from 'primevue/button';
import Message from 'primevue/message';
import { uploadBookCover } from '@/service/digipusApi';

const props = defineProps<{ bookId: string }>();
const emit = defineEmits<{ saved: []; busy: [value: boolean]; cancel: [] }>();
const picker = ref<HTMLInputElement>();
const file = ref<File>();
const preview = ref('');
const error = ref('');
const busy = ref(false);

function clearPreview() {
    if (preview.value) URL.revokeObjectURL(preview.value);
    preview.value = '';
}

function choose(event: Event) {
    const input = event.target as HTMLInputElement;
    const selected = input.files?.[0];
    input.value = '';
    if (!selected) return;
    clearPreview();
    file.value = undefined;
    error.value = '';
    if (!/\.(jpe?g|png)$/i.test(selected.name) || selected.size < 1 || selected.size > 2 * 1024 * 1024) {
        error.value = 'Pilih JPEG atau PNG yang tidak kosong, maksimal 2 MB.';
        return;
    }
    file.value = selected;
    preview.value = URL.createObjectURL(selected);
}

async function save() {
    if (!file.value || busy.value) return;
    busy.value = true;
    emit('busy', true);
    error.value = '';
    let saved = false;
    try {
        await uploadBookCover(props.bookId, file.value);
        saved = true;
    } catch (cause) {
        error.value = cause instanceof Error ? cause.message : 'Cover gagal disimpan. Coba lagi.';
    } finally {
        busy.value = false;
        emit('busy', false);
    }
    if (saved) emit('saved');
}

onUnmounted(clearPreview);
</script>

<template>
    <form class="grid gap-4" @submit.prevent="save">
        <input ref="picker" type="file" accept=".jpg,.jpeg,.png,image/jpeg,image/png" hidden
            :disabled="busy" @change="choose" />
        <div class="flex flex-wrap items-center gap-4">
            <img v-if="preview" :src="preview" alt="Pratinjau cover baru" class="h-28 w-20 rounded object-contain" />
            <div class="grid min-w-0 gap-2">
                <Button type="button" :label="file ? 'Pilih gambar lain' : 'Pilih gambar cover'" icon="pi pi-folder-open"
                    outlined :disabled="busy" class="justify-self-start" aria-describedby="cover-file-hint" @click="picker?.click()" />
                <small id="cover-file-hint">JPEG atau PNG, maksimal 2 MB.</small>
                <p v-if="file" class="m-0 break-all text-sm" role="status">{{ file.name }}</p>
            </div>
        </div>
        <Message v-if="error" severity="error" :closable="false">{{ error }}</Message>
        <div class="flex flex-wrap justify-end gap-2">
            <Button type="button" label="Batal" outlined severity="secondary" :disabled="busy" @click="emit('cancel')" />
            <Button type="submit" label="Simpan cover" icon="pi pi-check" :loading="busy" :disabled="!file || busy" />
        </div>
    </form>
</template>
