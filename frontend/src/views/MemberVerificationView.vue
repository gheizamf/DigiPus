<script setup lang="ts">
import { computed, ref } from 'vue';
import { useRoute } from 'vue-router';
import Button from 'primevue/button';
import InputText from 'primevue/inputtext';
import Password from 'primevue/password';
import { verifyMember } from '@/service/digipusApi';

const route = useRoute();
const token = computed(() => new URLSearchParams(route.hash.slice(1)).get('token') ?? '');
const validLink = computed(() => /^[\da-f]{8}(?:-[\da-f]{4}){3}-[\da-f]{12}$/i.test(token.value));
const name = ref('');
const password = ref('');
const confirmation = ref('');
const busy = ref(false);
const verified = ref(false);
const error = ref('');

async function submit() {
    if (busy.value || !validLink.value) return;
    error.value = '';
    if (password.value !== confirmation.value) {
        error.value = 'Konfirmasi kata sandi harus sama.';
        return;
    }
    if (password.value.length < 8 || new TextEncoder().encode(password.value).length > 72) {
        error.value = 'Gunakan kata sandi minimal 8 karakter dan maksimal 72 byte.';
        return;
    }
    busy.value = true;
    try {
        await verifyMember(token.value, name.value.trim(), password.value);
        password.value = '';
        confirmation.value = '';
        verified.value = true;
    } catch (cause) {
        error.value = cause instanceof Error ? cause.message : 'Verifikasi gagal. Coba lagi.';
    } finally {
        busy.value = false;
    }
}
</script>

<template>
    <section class="card mx-auto w-full max-w-lg" aria-labelledby="verify-heading">
        <h1 id="verify-heading" class="text-3xl font-semibold">Verifikasi email</h1>
        <template v-if="verified">
            <p role="status">Email sudah terverifikasi. Akunmu siap digunakan.</p>
            <RouterLink :to="{ name: 'member-login' }" class="p-button">Masuk ke DigiPus</RouterLink>
        </template>
        <p v-else-if="!validLink">Buka tautan dari email DigiPus atau minta tautan baru.</p>
        <form v-else class="mt-5 grid gap-4" @submit.prevent="submit">
            <p class="m-0">Lengkapi profil untuk mengaktifkan akun anggota.</p>
            <div>
                <label for="verify-name" class="mb-2 block">Nama lengkap</label>
                <InputText id="verify-name" v-model="name" required maxlength="120" autocomplete="name" fluid />
            </div>
            <div>
                <label for="verify-password" class="mb-2 block">Kata sandi</label>
                <Password input-id="verify-password" v-model="password" toggle-mask :feedback="false"
                    :input-props="{ required: true, autocomplete: 'new-password', 'aria-describedby': 'verify-hint' }" fluid />
                <small id="verify-hint">Minimal 8 karakter.</small>
            </div>
            <div>
                <label for="verify-confirmation" class="mb-2 block">Konfirmasi kata sandi</label>
                <Password input-id="verify-confirmation" v-model="confirmation" toggle-mask :feedback="false"
                    :input-props="{ required: true, autocomplete: 'new-password' }" fluid />
            </div>
            <p v-if="error" role="alert" class="m-0">{{ error }}</p>
            <Button type="submit" label="Aktifkan akun" :loading="busy" />
        </form>
        <RouterLink v-if="!verified" :to="{ name: 'member-register' }" class="mt-5 inline-block underline">
            Minta tautan baru
        </RouterLink>
    </section>
</template>
