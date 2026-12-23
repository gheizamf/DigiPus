<script setup lang="ts">
import { ref } from 'vue';
import Button from 'primevue/button';
import InputText from 'primevue/inputtext';
import { registerMember } from '@/service/digipusApi';

const email = ref('');
const sent = ref(false);
const busy = ref(false);
const error = ref('');

async function submit() {
    if (busy.value) return;
    busy.value = true;
    error.value = '';
    try {
        await registerMember(email.value.trim());
        sent.value = true;
    } catch (cause) {
        error.value = cause instanceof Error ? cause.message : 'Pendaftaran gagal. Coba lagi.';
    } finally {
        busy.value = false;
    }
}
</script>

<template>
    <section class="card mx-auto w-full max-w-lg" aria-labelledby="register-heading">
        <h1 id="register-heading" class="text-3xl font-semibold">Daftar anggota</h1>
        <p class="mt-2">Gunakan email yang bisa kamu buka. Tautan verifikasi akan dikirim ke alamat tersebut.</p>
        <form class="mt-6 grid gap-4" @submit.prevent="submit">
            <div>
                <label for="register-email" class="mb-2 block">Alamat email</label>
                <InputText id="register-email" v-model="email" type="email" autocomplete="email"
                    required maxlength="254" fluid :disabled="busy"
                    :aria-invalid="Boolean(error)" :aria-describedby="error ? 'register-error' : undefined"
                    @update:model-value="sent = false; error = ''" />
            </div>
            <p v-if="error" id="register-error" role="alert" class="m-0">{{ error }}</p>
            <p v-if="sent" role="status" class="m-0">
                Jika alamat bisa didaftarkan, tautan dikirim dan berlaku 30 menit.
                Periksa folder spam. Kamu bisa meminta tautan baru setelah satu menit.
            </p>
            <Button type="submit" :label="sent ? 'Kirim ulang tautan' : 'Kirim tautan verifikasi'" :loading="busy" />
        </form>
        <RouterLink :to="{ name: 'member-login' }" class="mt-5 inline-block underline">Masuk ke DigiPus</RouterLink>
    </section>
</template>
