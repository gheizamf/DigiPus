import { createRouter, createWebHistory } from 'vue-router';
import AppLayout from '@/layout/AppLayout.vue';
import { useDemoAuth } from '@/composables/useDemoAuth';

const router = createRouter({
    history: createWebHistory(),
    routes: [{
        path: '/',
        component: AppLayout,
        children: [
            {
                path: '',
                name: 'home',
                component: () => import('@/views/HomeView.vue')
            },
            {
                path: 'katalog',
                name: 'catalog',
                component: () => import('@/views/CatalogView.vue')
            },
            {
                path: 'katalog/:id',
                name: 'book-detail',
                component: () => import('@/views/BookDetailView.vue')
            },
            {
                path: 'daftar',
                name: 'member-register',
                component: () => import('@/views/MemberRegistrationView.vue')
            },
            {
                path: 'verifikasi-email',
                name: 'member-verify',
                component: () => import('@/views/MemberVerificationView.vue')
            },
            {
                path: 'masuk',
                name: 'member-login',
                component: () => import('@/views/MemberAuthView.vue')
            },
            {
                path: 'rak-saya',
                name: 'my-shelf',
                component: () => import('@/views/MyShelfView.vue')
            },
            {
                path: 'antrean-saya',
                name: 'my-queue',
                component: () => import('@/views/MyQueueView.vue')
            },
            {
                path: 'baca/:id',
                name: 'book-reader',
                component: () => import('@/views/BookReaderView.vue')
            },
            {
                path: 'jadwal-membaca',
                name: 'reading-schedule',
                component: () => import('@/views/ReadingScheduleView.vue')
            },
            {
                path: 'akun-saya',
                name: 'member-account',
                meta: { requiresMember: true },
                component: () => import('@/views/AccountView.vue')
            },
            {
                path: 'notifikasi',
                name: 'notifications',
                meta: { requiresMember: true },
                component: () => import('@/views/NotificationsView.vue')
            },
            {
                path: 'akses-ditolak',
                name: 'access-denied',
                component: () => import('@/views/AccessDeniedView.vue')
            },
            {
                path: 'petugas',
                name: 'staff-dashboard',
                meta: { requiresStaff: true },
                component: () => import('@/views/StaffDashboardView.vue')
            },
            {
                path: 'petugas/koleksi',
                name: 'staff-collection',
                meta: { requiresStaff: true },
                component: () => import('@/views/StaffCollectionView.vue')
            },
            {
                path: 'petugas/kebijakan-peminjaman',
                name: 'borrowing-policy',
                meta: { requiresStaff: true },
                component: () => import('@/views/BorrowingPolicyView.vue')
            },
            {
                path: ':pathMatch(.*)*',
                name: 'not-found',
                component: () => import('@/views/NotFoundView.vue')
            }
        ]
    }]
});

const { session, isStaff, initializeSession, refreshSession } = useDemoAuth();

router.beforeEach(async (to) => {
    await initializeSession();
    if (to.meta.requiresMember || to.meta.requiresStaff) await refreshSession();
    if (to.meta.requiresMember && session.value?.role !== 'member') {
        return { name: isStaff.value ? 'staff-collection' : 'member-login', replace: true };
    }

    if (to.name === 'access-denied') {
        if (!session.value) {
            return { name: 'member-login', replace: true };
        }

        if (isStaff.value) {
            return { name: 'staff-collection', replace: true };
        }

        return true;
    }

    if (!to.meta.requiresStaff || isStaff.value) {
        return true;
    }

    if (!session.value) {
        return { name: 'member-login', replace: true };
    }

    return { name: 'access-denied', replace: true };
});

export default router;
