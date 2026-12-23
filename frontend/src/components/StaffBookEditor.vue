<script setup lang="ts">
import { computed, onUnmounted, reactive, ref } from 'vue';
import Button from 'primevue/button';
import Checkbox from 'primevue/checkbox';
import InputNumber from 'primevue/inputnumber';
import InputText from 'primevue/inputtext';
import Message from 'primevue/message';
import Textarea from 'primevue/textarea';
import BookCover from '@/components/BookCover.vue';
import type { Book, BookInput } from '@/data/books';
import { ApiError, saveStaffBook, uploadBookCover, uploadStaffPdf } from '@/service/digipusApi';

const props = defineProps<{ book?: Readonly<Book> }>();
const emit = defineEmits<{
    busy: [value: boolean];
    changed: [];
    saved: [title: string];
    cancel: [];
}>();

const draft = reactive({
    title: props.book?.title ?? '',
    author: props.book?.author ?? '',
    category: props.book?.category ?? '',
    isbn: props.book?.isbn ?? '',
    synopsis: props.book?.synopsis ?? '',
    copies: (props.book?.copies ?? 1) as number | null,
    available: props.book?.available ?? true
});
const bookId = ref<string | null>(props.book?.id ?? null);
const busy = ref(false);
const step = ref('');
const formError = ref('');
const coverError = ref('');
const pdfError = ref('');
const invalidCover = ref(false);
const invalidPdf = ref(false);
const hasPartialSave = ref(false);
const coverStored = ref(false);
const pdfStored = ref(false);
let savedMetadata = props.book ? JSON.stringify({
    title: draft.title.trim(), author: draft.author.trim(), category: draft.category.trim(),
    isbn: draft.isbn.trim() || undefined, synopsis: draft.synopsis.trim(), copies: draft.copies, available: draft.available
}) : undefined;

const coverPicker = ref<HTMLInputElement>();
const pdfPicker = ref<HTMLInputElement>();
const cover = ref<File>();
const pdf = ref<File>();
const coverPreview = ref('');
const storedCoverPreview = ref('');
const pdfPreview = ref('');
const size = new Intl.NumberFormat('id-ID', { maximumFractionDigits: 1 });
const fileSize = (file: File) => size.format(file.size / (1024 * 1024)) + ' MB';
const previewTitle = computed(() => draft.title.trim() || 'Judul e-book');

function selectCover(event: Event) {
    const picker = event.target as HTMLInputElement;
    const selected = picker.files?.[0];
    picker.value = '';
    if (!selected) return;
    clearCover();
    if (!/\.(jpe?g|png)$/i.test(selected.name) || selected.size === 0 || selected.size > 2 * 1024 * 1024) {
        invalidCover.value = true;
        coverError.value = 'Pilih JPEG atau PNG yang tidak kosong, maksimal 2 MB.';
        return;
    }
    cover.value = selected;
    coverPreview.value = URL.createObjectURL(selected);
}

function selectPdf(event: Event) {
    const picker = event.target as HTMLInputElement;
    const selected = picker.files?.[0];
    picker.value = '';
    if (!selected) return;
    clearPdf();
    if (!/\.pdf$/i.test(selected.name) || selected.size === 0 || selected.size > 20 * 1024 * 1024) {
        invalidPdf.value = true;
        pdfError.value = 'Pilih PDF yang tidak kosong dan berukuran maksimal 20 MB.';
        return;
    }
    pdf.value = selected;
    pdfPreview.value = URL.createObjectURL(selected);
}

function clearCover() {
    if (coverPreview.value) URL.revokeObjectURL(coverPreview.value);
    coverPreview.value = '';
    cover.value = undefined;
    coverError.value = '';
    invalidCover.value = false;
}

function clearPdf() {
    if (pdfPreview.value) URL.revokeObjectURL(pdfPreview.value);
    pdfPreview.value = '';
    pdf.value = undefined;
    pdfError.value = '';
    invalidPdf.value = false;
}

function describeError(cause: unknown) {
    if (cause instanceof ApiError && (cause.status === 401 || cause.status === 403)) {
        return 'Sesi ditolak. Masuk kembali sebagai petugas.';
    }
    if (cause instanceof ApiError && cause.status === 413) return 'File melebihi batas ukuran server.';
    return cause instanceof Error ? cause.message : 'Penyimpanan gagal. Coba lagi.';
}

async function save() {
    if (busy.value || invalidCover.value || invalidPdf.value) return;
    formError.value = '';
    const copies = draft.copies;
    if (copies === null || !Number.isInteger(copies) || copies < 1 || copies > 999) {
        formError.value = 'Masukkan 1 sampai 999 eksemplar.';
        return;
    }
    const input: BookInput = {
        title: draft.title.trim(), author: draft.author.trim(), category: draft.category.trim(),
        isbn: draft.isbn.trim() || undefined, synopsis: draft.synopsis.trim(), copies, available: draft.available
    };
    if (!input.title || !input.author || !input.category || !input.synopsis) {
        formError.value = 'Isi judul, penulis, kategori, dan sinopsis.';
        return;
    }
    const fingerprint = JSON.stringify(input);
    busy.value = true;
    emit('busy', true);
    let changed = false;
    try {
        let id = bookId.value;
        if (!id || savedMetadata !== fingerprint) {
            step.value = 'Menyimpan informasi buku…';
            id = await saveStaffBook(input, id);
            bookId.value = id;
            savedMetadata = fingerprint;
            changed = true;
        }

        if (cover.value) {
            step.value = 'Mengunggah cover…';
            coverError.value = '';
            try {
                await uploadBookCover(id, cover.value);
                if (storedCoverPreview.value) URL.revokeObjectURL(storedCoverPreview.value);
                storedCoverPreview.value = coverPreview.value;
                coverPreview.value = '';
                cover.value = undefined;
                coverStored.value = true;
                changed = true;
            } catch (cause) {
                coverError.value = describeError(cause);
            }
        }

        if (pdf.value) {
            step.value = 'Mengunggah PDF…';
            pdfError.value = '';
            try {
                await uploadStaffPdf(id, pdf.value);
                clearPdf();
                pdfStored.value = true;
                changed = true;
            } catch (cause) {
                pdfError.value = describeError(cause);
            }
        }

        hasPartialSave.value = Boolean(cover.value || pdf.value);
        if (!hasPartialSave.value) emit('saved', input.title);
        else if (changed) emit('changed');
    } catch (cause) {
        formError.value = describeError(cause);
    } finally {
        step.value = '';
        busy.value = false;
        emit('busy', false);
    }
}

onUnmounted(() => {
    if (storedCoverPreview.value) URL.revokeObjectURL(storedCoverPreview.value);
    clearCover();
    clearPdf();
});
</script>

<template>
    <form class="ebook-editor" @submit.prevent="save">
        <div class="ebook-editor-grid">
            <fieldset class="editor-fields" :disabled="busy">
                <legend>Informasi buku</legend>
                <div class="editor-field">
                    <label for="ebook-title">Judul</label>
                    <InputText id="ebook-title" v-model="draft.title" required maxlength="200" fluid :disabled="busy" />
                </div>
                <div class="editor-pair">
                    <div class="editor-field">
                        <label for="ebook-author">Penulis</label>
                        <InputText id="ebook-author" v-model="draft.author" required maxlength="180" fluid :disabled="busy" />
                    </div>
                    <div class="editor-field">
                        <label for="ebook-category">Kategori</label>
                        <InputText id="ebook-category" v-model="draft.category" required maxlength="100" fluid :disabled="busy" />
                    </div>
                </div>
                <div class="editor-field">
                    <label for="ebook-synopsis">Sinopsis</label>
                    <Textarea id="ebook-synopsis" v-model="draft.synopsis" rows="4" required maxlength="1500" fluid :disabled="busy" />
                </div>
                <div class="editor-pair">
                    <div class="editor-field">
                        <label for="ebook-isbn">ISBN (opsional)</label>
                        <InputText id="ebook-isbn" v-model="draft.isbn" maxlength="24" fluid :disabled="busy" />
                    </div>
                    <div class="editor-field">
                        <label for="ebook-copies">Jumlah eksemplar</label>
                        <InputNumber input-id="ebook-copies" v-model="draft.copies" :min="1" :max="999"
                            :use-grouping="false" fluid :disabled="busy" />
                    </div>
                </div>
                <div class="flex items-center gap-2">
                    <Checkbox v-model="draft.available" input-id="ebook-lending" binary :disabled="busy" />
                    <label for="ebook-lending">Izinkan peminjaman</label>
                </div>
            </fieldset>

            <div class="editor-media">
                <section class="editor-panel" aria-labelledby="ebook-cover-heading">
                    <h2 id="ebook-cover-heading">Cover dan pratinjau katalog</h2>
                    <div class="editor-preview">
                        <img v-if="coverPreview || storedCoverPreview" :src="coverPreview || storedCoverPreview" alt="Pratinjau cover e-book" class="editor-cover" />
                        <BookCover v-else :book="book ?? { id: '' }" class="editor-cover" />
                        <div class="min-w-0">
                            <p v-if="draft.category" class="editor-muted">{{ draft.category }}</p>
                            <strong>{{ previewTitle }}</strong>
                            <p v-if="draft.author" class="editor-muted">{{ draft.author }}</p>
                        </div>
                    </div>
                    <input ref="coverPicker" type="file" accept=".jpg,.jpeg,.png,image/jpeg,image/png" hidden
                        :disabled="busy" @change="selectCover" />
                    <div class="editor-actions">
                        <Button type="button" size="small" outlined icon="pi pi-image" :disabled="busy"
                            :label="cover || book?.hasCover || coverStored ? 'Ganti cover' : 'Pilih cover'"
                            aria-describedby="ebook-cover-hint" @click="coverPicker?.click()" />
                        <Button v-if="cover || invalidCover" type="button" size="small" text severity="secondary"
                            label="Batalkan pilihan" :disabled="busy" @click="clearCover" />
                    </div>
                    <small id="ebook-cover-hint">JPEG atau PNG, maksimal 2 MB.</small>
                    <p v-if="cover" class="editor-muted">{{ cover.name }} · {{ fileSize(cover) }}</p>
                    <p v-else-if="coverStored" class="editor-muted" role="status">Cover baru tersimpan.</p>
                    <Message v-if="coverError" severity="error" :closable="false">{{ coverError }}</Message>
                </section>

                <section class="editor-panel" aria-labelledby="ebook-pdf-heading">
                    <h2 id="ebook-pdf-heading">PDF e-book</h2>
                    <p v-if="pdf" class="editor-muted">{{ pdf.name }} · {{ fileSize(pdf) }}</p>
                    <p v-else class="editor-muted">
                        {{ pdfStored ? 'PDF baru tersimpan.' : book?.pdfPages ? 'PDF terpasang · ' + book.pdfPages + ' halaman' : 'Belum ada PDF.' }}
                    </p>
                    <input ref="pdfPicker" type="file" accept=".pdf,application/pdf" hidden :disabled="busy" @change="selectPdf" />
                    <div class="editor-actions">
                        <Button type="button" size="small" outlined icon="pi pi-folder-open" :disabled="busy"
                            :label="pdf || book?.pdfPages || pdfStored ? 'Pilih PDF pengganti' : 'Pilih PDF'"
                            aria-describedby="ebook-pdf-hint" @click="pdfPicker?.click()" />
                        <a v-if="pdfPreview" :href="pdfPreview" target="_blank" rel="noopener noreferrer"
                            class="editor-preview-link">Pratinjau PDF di tab baru</a>
                        <Button v-if="pdf || invalidPdf" type="button" size="small" text severity="secondary" label="Batalkan pilihan"
                            :disabled="busy" @click="clearPdf" />
                    </div>
                    <small id="ebook-pdf-hint">Tanpa kata sandi, maksimal 20 MB dan 500 halaman.</small>
                    <Message v-if="pdfError" severity="error" :closable="false">{{ pdfError }}</Message>
                </section>
            </div>
        </div>

        <Message v-if="hasPartialSave" severity="warn" :closable="false">
            Informasi buku sudah tersimpan. Periksa pesan pada file yang gagal lalu simpan kembali untuk mencoba ulang.
        </Message>
        <Message v-if="formError" severity="error" :closable="false">{{ formError }}</Message>
        <div class="editor-footer">
            <span v-if="step" role="status">{{ step }}</span>
            <div class="editor-actions">
                <Button type="button" :label="hasPartialSave ? 'Tutup' : 'Batal'" severity="secondary" outlined
                    :disabled="busy" @click="emit('cancel')" />
                <Button type="submit" :label="hasPartialSave ? 'Simpan kembali' : 'Simpan e-book'" icon="pi pi-check"
                    :loading="busy" :disabled="busy || invalidCover || invalidPdf" />
            </div>
        </div>
    </form>
</template>

<style scoped>
.ebook-editor, .editor-fields, .editor-media, .editor-panel, .editor-field {
    display: grid;
    align-content: start;
    gap: .75rem;
    min-width: 0;
}
.ebook-editor-grid, .editor-pair { display: grid; min-width: 0; gap: 1rem; }
.editor-fields { margin: 0; padding: 0; border: 0; }
.editor-fields legend { padding: 0; margin-bottom: .75rem; }
.editor-fields legend, .editor-panel h2 { font-size: 1.125rem; font-weight: 650; }
.editor-panel h2 { margin: 0; }
.editor-field label { font-weight: 500; }
.editor-panel { padding: .875rem; border: 1px solid var(--surface-border); border-radius: .625rem; }
.editor-preview { display: grid; grid-template-columns: 3.5rem minmax(0, 1fr); gap: .75rem; align-items: center; overflow-wrap: anywhere; }
.editor-cover { width: 3.5rem; height: 4.75rem; border-radius: .375rem; object-fit: contain; }
.editor-muted { margin: 0; color: var(--text-color-secondary); overflow-wrap: anywhere; }
.editor-actions, .editor-footer { display: flex; align-items: center; flex-wrap: wrap; gap: .625rem; }
.editor-footer { justify-content: space-between; padding-top: 1rem; border-top: 1px solid var(--surface-border); }
.editor-footer .editor-actions { margin-inline-start: auto; }
.editor-preview-link { text-decoration: underline; font-size: .875rem; }
@media (min-width: 40rem) { .editor-pair { grid-template-columns: repeat(2, minmax(0, 1fr)); } }
@media (min-width: 62rem) { .ebook-editor-grid { grid-template-columns: minmax(0, 1.15fr) minmax(0, 1fr); gap: 1.25rem; } }
</style>
