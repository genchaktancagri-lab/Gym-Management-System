/* ==========================================================================
   PulseFit Pro — Multi-Role Frontend Application Logic (Admin / Trainer / Member)
   ========================================================================== */

const state = {
    currentUser: null, // { role: 'ADMIN'|'TRAINER'|'MEMBER', id, fullName, usernameOrPhone, gender, photoData }
    selectedAuthRole: 'ADMIN',
    currentView: 'dashboard',
    dbConnected: false,
    dbStatus: null,

    // Admin data
    members: [],
    trainers: [],
    programs: [],
    pricing: {
        basePrices: { 1: 1500, 3: 4000, 6: 7200, 12: 12600 },
        campaigns: []
    },
    selectedProgramId: null,
    memberGenderFilter: 'ALL',
    memberPaymentFilter: 'ALL',
    memberSearch: '',
    trainerGenderFilter: 'ALL',

    // Admin payments & login logs
    paymentsData: {
        totalRevenue: 0,
        cashTotal: 0,
        cardTotal: 0,
        totalCount: 0,
        cashCount: 0,
        cardCount: 0,
        payments: []
    },
    paymentsMethodFilter: 'ALL',
    loginLogs: [],
    loginLogsRoleFilter: 'ALL',

    // Trainer portal data
    trainerPortal: null,
    trainerPrograms: [],
    tpGenderFilter: 'ALL',
    programEditor: {
        mode: 'member', // 'member' | 'create-template' | 'edit-template'
        memberId: null,
        memberName: '',
        hasCustomProgram: false,
        templateId: null,
        days: []
    },

    // Member portal data & simulated payment
    memberPortal: null,
    memberTrainers: [],
    mpTrainerGenderFilter: 'ALL',
    campaignSelectedMonths: { STUDENT: 3, EARLY_BIRD: 3 },
    paymentContext: null,
    selectedPaymentMethod: 'CARD',
    paymentProcessing: false
};

const VIEW_META = {
    dashboard: {
        title: 'Genel Bakış',
        subtitle: 'Üye istatistikleri, gelir özeti, cinsiyet dağılımı ve antrenör doluluk durumu'
    },
    members: {
        title: 'Üye Yönetimi',
        subtitle: 'Kampanyalı üyelik paketleri, canlı kalan süre takibi, otomatik antrenör atama ve VKİ programı'
    },
    trainers: {
        title: 'Antrenör Yönetimi',
        subtitle: 'Antrenör deneyimi, uzmanlık rozetleri, fotoğraf ve iş yükü doluluk oranları'
    },
    payments: {
        title: 'Ödemeler / Kasa',
        subtitle: 'Toplam gelir, nakit kasa, kartlı tahsilat özetleri ve tüm ödeme işlemleri geçmişi'
    },
    'login-logs': {
        title: 'Giriş Logları',
        subtitle: 'Üye ve antrenörlerin sisteme giriş tarih ve saat kayıtları'
    },
    programs: {
        title: 'Program Şablonları',
        subtitle: 'VKİ (BMI) kategorilerine göre otomatik atanan haftalık antrenman planları'
    },
    database: {
        title: 'Veritabanı Ayarları',
        subtitle: 'MySQL (saf JDBC) bağlantı durumu, test ve şifre yapılandırması'
    },
    'trainer-dashboard': {
        title: 'Antrenör Panelim',
        subtitle: 'Profiliniz, deneyim rozetiniz ve size atanmış sporcuların anlık özeti'
    },
    'trainer-members': {
        title: 'Sporcularım',
        subtitle: 'Sadece size atanmış üyeler, ölçüm/not güncelleme ve program takibi'
    },
    'trainer-profile': {
        title: 'Profilim & Güvenlik',
        subtitle: 'Antrenör profil fotoğrafınızı, iletişim bilgilerinizi ve şifrenizi güncelleyin'
    },
    'member-overview': {
        title: 'Üyelik Özetim',
        subtitle: 'Canlı üyelik kalan süreniz, VKİ durumunuz ve atanmış antrenörünüz'
    },
    'member-program': {
        title: 'Antrenman & Beslenme Programım',
        subtitle: 'Boy, kilo ve VKİ değerinize göre size özel hazırlanmış haftalık plan'
    },
    'member-trainers': {
        title: 'Antrenör Değiştir',
        subtitle: 'Müsait antrenörleri inceleyip dilediğiniz zaman antrenörünüzü değiştirin'
    },
    'member-profile': {
        title: 'Ölçümlerim & Profil',
        subtitle: 'Güncel boy/kilo ölçümlerinizi, fotoğrafınızı ve giriş şifrenizi yönetin'
    },
    'member-campaigns': {
        title: 'Paketler & Kampanyalar',
        subtitle: 'Mevcut aktif paketinizi görün; tek tıkla paketinizi yükseltin veya düşürün'
    }
};

// ==================== INITIALIZATION ====================

document.addEventListener('DOMContentLoaded', async () => {
    selectAuthRole('ADMIN');
    await loadPricingCatalog();
    await checkDatabaseStatus(false);
    await checkCurrentSession();
});

async function apiRequest(url, options = {}) {
    const config = {
        headers: { 'Content-Type': 'application/json' },
        credentials: 'same-origin',
        ...options
    };
    const response = await fetch(url, config);
    const text = await response.text();
    let data = null;
    try {
        data = text ? JSON.parse(text) : null;
    } catch {
        data = { error: text };
    }
    if (!response.ok) {
        const err = new Error(data?.error || data?.message || `Sunucu hatası (${response.status})`);
        err.status = response.status;
        err.dbError = Boolean(data?.dbError);
        err.authError = Boolean(data?.authError);
        err.data = data;
        throw err;
    }
    return data;
}

async function loadPricingCatalog() {
    try {
        const catalog = await apiRequest('/api/pricing');
        if (catalog) {
            state.pricing = catalog;
            renderPricingStrip();
        }
    } catch {
        // default fallback already set
    }
}

// ==================== AUTHENTICATION & ROLE ROUTING ====================

async function checkCurrentSession() {
    try {
        const res = await apiRequest('/api/auth/me');
        if (res && res.authenticated && res.user) {
            await enterAuthenticatedApp(res.user);
        } else {
            showAuthScreen();
        }
    } catch {
        showAuthScreen();
    }
}

function showAuthScreen() {
    state.currentUser = null;
    document.getElementById('authScreen').classList.remove('hidden');
    document.getElementById('appShell').classList.add('hidden');
    if (!state.dbConnected) {
        const warn = document.getElementById('authDbWarning');
        warn.classList.remove('hidden');
        document.getElementById('authDbWarningText').textContent =
            state.dbStatus?.lastError || 'MySQL bağlantısı kurulamadı. Lütfen ayarları kontrol edin.';
    } else {
        document.getElementById('authDbWarning').classList.add('hidden');
    }
}

function selectAuthRole(role) {
    state.selectedAuthRole = role;
    document.querySelectorAll('#authRoleTabs .auth-role-tab').forEach(btn => {
        btn.classList.toggle('active', btn.dataset.role === role);
    });

    const titleEl = document.getElementById('authCardTitle');
    const descEl = document.getElementById('authCardDesc');
    const idLabel = document.getElementById('authIdentifierLabel');
    const idInput = document.getElementById('authIdentifier');
    const hintBox = document.getElementById('authHintBox');
    const regCta = document.getElementById('memberRegisterCta');

    idInput.value = '';
    document.getElementById('authPassword').value = '';

    if (role === 'ADMIN') {
        titleEl.textContent = 'Yönetici Girişi';
        descEl.textContent = 'Tüm üyeler, antrenörler, gelir ve sistem ayarları için giriş yapın.';
        idLabel.textContent = 'Kullanıcı Adı';
        idInput.placeholder = 'admin';
        hintBox.innerHTML = `
            <span>Varsayılan Yönetici:</span>
            <button type="button" class="hint-fill-btn" onclick="fillDemoLogin('ADMIN')">admin / admin123 (Doldur)</button>
        `;
        regCta.classList.add('hidden');
    } else if (role === 'TRAINER') {
        titleEl.textContent = 'Antrenör Girişi';
        descEl.textContent = 'Sadece size atanmış sporcuları, ölçümleri ve programları yönetin.';
        idLabel.textContent = 'Telefon Numarası';
        idInput.placeholder = '0532 410 22 11';
        hintBox.innerHTML = `
            <span>Örnek Antrenör (Selin Kaya):</span>
            <button type="button" class="hint-fill-btn" onclick="fillDemoLogin('TRAINER')">0532 410 22 11 / 123456 (Doldur)</button>
        `;
        regCta.classList.add('hidden');
    } else {
        titleEl.textContent = 'Üye Girişi';
        descEl.textContent = 'Kişisel antrenman programınızı, kalan gününüzü ve antrenörünüzü görün.';
        idLabel.textContent = 'Kayıtlı Telefon Numaranız';
        idInput.placeholder = '05XX XXX XX XX';
        hintBox.innerHTML = `
            <span>İlk girişte varsayılan şifre <strong>123456</strong>'dır (kayıtta özel şifre belirleyebilirsiniz).</span>
        `;
        regCta.classList.remove('hidden');
    }
}

function fillDemoLogin(role) {
    if (role === 'ADMIN') {
        document.getElementById('authIdentifier').value = 'admin';
        document.getElementById('authPassword').value = 'admin123';
    } else if (role === 'TRAINER') {
        document.getElementById('authIdentifier').value = '0532 410 22 11';
        document.getElementById('authPassword').value = '123456';
    }
}

async function submitLogin(event) {
    event.preventDefault();
    if (!state.dbConnected) {
        showToast('MySQL Bağlı Değil', 'Giriş yapmadan önce MySQL bağlantı ayarlarını tamamlayın.', 'warning');
        openDbModal();
        return;
    }

    const identifier = document.getElementById('authIdentifier').value.trim();
    const password = document.getElementById('authPassword').value;

    try {
        const res = await apiRequest('/api/auth/login', {
            method: 'POST',
            body: JSON.stringify({
                role: state.selectedAuthRole,
                identifier,
                password
            })
        });
        showToast('Giriş Başarılı', res.message || 'Hoş geldiniz!', 'success');
        await enterAuthenticatedApp(res.user);
    } catch (err) {
        showToast('Giriş Başarısız', err.message, 'error');
    }
}

async function logout() {
    try {
        await apiRequest('/api/auth/logout', { method: 'POST' });
    } catch {
        // ignore
    }
    state.campaignSelectedMonths = { STUDENT: 3, EARLY_BIRD: 3 };
    showAuthScreen();
    showToast('Çıkış Yapıldı', 'Oturumunuz güvenli şekilde kapatıldı.', 'info');
}

async function enterAuthenticatedApp(user) {
    state.currentUser = user;
    document.getElementById('authScreen').classList.add('hidden');
    document.getElementById('appShell').classList.remove('hidden');

    renderSessionSidebar(user);

    // Show only role's navigation menu
    document.querySelectorAll('.role-nav').forEach(nav => nav.classList.add('hidden'));
    const roleNav = document.getElementById(`nav-${user.role}`);
    if (roleNav) roleNav.classList.remove('hidden');

    // Role-specific UI elements
    const addMemberBtn = document.getElementById('topbarAddMemberBtn');
    const dbStatusPill = document.getElementById('dbStatusPill');

    if (user.role === 'ADMIN') {
        document.getElementById('sidebarRoleLabel').textContent = 'Yönetici Paneli';
        addMemberBtn.classList.remove('hidden');
        dbStatusPill.classList.remove('hidden');
        switchView('dashboard');
        await loadAdminData();
    } else if (user.role === 'TRAINER') {
        document.getElementById('sidebarRoleLabel').textContent = 'Antrenör Portalı';
        addMemberBtn.classList.add('hidden');
        dbStatusPill.classList.add('hidden');
        switchView('trainer-dashboard');
        await loadTrainerPortalData();
    } else if (user.role === 'MEMBER') {
        document.getElementById('sidebarRoleLabel').textContent = 'Üye Portalı';
        addMemberBtn.classList.add('hidden');
        dbStatusPill.classList.add('hidden');
        switchView('member-overview');
        await loadMemberPortalData();
    }
}

function renderSessionSidebar(user) {
    const roleLabels = { ADMIN: '🛡️ Yönetici', TRAINER: '🏅 Antrenör', MEMBER: '🏋️ Üye' };
    document.getElementById('sessionUserName').textContent = user.fullName || user.usernameOrPhone;
    document.getElementById('sessionUserRole').textContent = roleLabels[user.role] || user.role;

    const avatarEl = document.getElementById('sessionAvatar');
    avatarEl.className = `avatar ${user.gender === 'KADIN' ? 'female' : 'male'}`;
    if (user.photoData) {
        avatarEl.innerHTML = `<img src="${user.photoData}" alt="${escapeAttr(user.fullName || '')}">`;
    } else {
        const parts = (user.fullName || 'PF').split(' ');
        avatarEl.textContent = getInitials(parts[0], parts[1] || '');
    }
}

async function refreshCurrentView() {
    if (!state.currentUser) return;
    if (state.currentUser.role === 'ADMIN') {
        await checkDatabaseStatus(false);
        if (state.dbConnected) {
            await loadAdminData();
            showToast('Güncellendi', 'Yönetici verileri yenilendi.', 'info');
        }
    } else if (state.currentUser.role === 'TRAINER') {
        await loadTrainerPortalData();
        showToast('Güncellendi', 'Antrenör paneli verileri yenilendi.', 'info');
    } else {
        await loadMemberPortalData();
        showToast('Güncellendi', 'Üyelik bilgileriniz ve kalan süreniz yenilendi.', 'info');
    }
}

// ==================== NAVIGATION ====================

function switchView(viewName) {
    state.currentView = viewName;

    const activeNavId = state.currentUser ? `nav-${state.currentUser.role}` : 'nav-ADMIN';
    document.querySelectorAll(`#${activeNavId} .nav-item`).forEach(btn => {
        btn.classList.toggle('active', btn.dataset.view === viewName);
    });

    document.querySelectorAll('.view-section').forEach(sec => {
        sec.classList.toggle('active', sec.id === `view-${viewName}`);
    });

    const meta = VIEW_META[viewName] || VIEW_META.dashboard;
    document.getElementById('pageTitle').textContent = meta.title;
    document.getElementById('pageSubtitle').textContent = meta.subtitle;

    toggleSidebar(false);

    // Sekme değişiminde veritabanından güncel kayıtları otomatik yenile
    if (state.currentUser && state.dbConnected) {
        if (state.currentUser.role === 'ADMIN') {
            if (viewName === 'payments') {
                loadAdminPaymentsOnly();
            } else if (viewName === 'login-logs') {
                loadAdminLoginLogsOnly();
            } else if (viewName === 'members') {
                loadAdminMembersOnly();
            }
        } else if (state.currentUser.role === 'MEMBER') {
            if (viewName === 'member-campaigns' || viewName === 'member-overview') {
                loadMemberPortalData();
            }
        }
    }
}

async function loadAdminPaymentsOnly() {
    try {
        const paymentsData = await apiRequest('/api/payments');
        state.paymentsData = paymentsData || {
            totalRevenue: 0, cashTotal: 0, cardTotal: 0,
            totalCount: 0, cashCount: 0, cardCount: 0, payments: []
        };
        const payBadge = document.getElementById('navPaymentCount');
        if (payBadge) payBadge.textContent = (state.paymentsData.payments || []).length;
        renderPaymentsView();
    } catch (err) {
        if (err.authError) showAuthScreen();
    }
}

async function loadAdminLoginLogsOnly() {
    try {
        const loginLogs = await apiRequest('/api/login-logs');
        state.loginLogs = loginLogs || [];
        const logBadge = document.getElementById('navLoginLogCount');
        if (logBadge) logBadge.textContent = state.loginLogs.length;
        renderLoginLogsView();
    } catch (err) {
        if (err.authError) showAuthScreen();
    }
}

async function loadAdminMembersOnly() {
    try {
        const members = await apiRequest('/api/members');
        state.members = members || [];
        const memBadge = document.getElementById('navMemberCount');
        if (memBadge) memBadge.textContent = state.members.length;
        renderMembersTable();
    } catch (err) {
        if (err.authError) showAuthScreen();
    }
}

function toggleSidebar(open) {
    document.getElementById('sidebar').classList.toggle('open', open);
    document.getElementById('sidebarBackdrop').classList.toggle('open', open);
}

// ==================== ADMIN DATA LOAD ====================

async function loadAdminData() {
    try {
        const [dashboard, members, trainers, programs, paymentsData, loginLogs] = await Promise.all([
            apiRequest('/api/dashboard'),
            apiRequest('/api/members'),
            apiRequest('/api/trainers'),
            apiRequest('/api/programs'),
            apiRequest('/api/payments'),
            apiRequest('/api/login-logs')
        ]);
        state.members = members || [];
        state.trainers = trainers || [];
        state.programs = programs || [];
        state.paymentsData = paymentsData || {
            totalRevenue: 0, cashTotal: 0, cardTotal: 0,
            totalCount: 0, cashCount: 0, cardCount: 0, payments: []
        };
        state.loginLogs = loginLogs || [];

        document.getElementById('navMemberCount').textContent = state.members.length;
        document.getElementById('navTrainerCount').textContent = state.trainers.length;
        const payBadge = document.getElementById('navPaymentCount');
        if (payBadge) payBadge.textContent = (state.paymentsData.payments || []).length;
        const logBadge = document.getElementById('navLoginLogCount');
        if (logBadge) logBadge.textContent = state.loginLogs.length;

        renderDashboard(dashboard);
        renderMembersTable();
        renderTrainersGrid();
        renderPaymentsView();
        renderLoginLogsView();
        renderProgramsView();
    } catch (err) {
        if (err.authError) {
            showAuthScreen();
        } else if (err.dbError) {
            await checkDatabaseStatus(true);
        } else {
            showToast('Veriler Yüklenemedi', err.message, 'error');
        }
    }
}

// ==================== TRAINER PORTAL DATA & RENDER ====================

async function loadTrainerPortalData() {
    try {
        const [data, programs, trainerPrograms] = await Promise.all([
            apiRequest('/api/portal/trainer/dashboard'),
            apiRequest('/api/programs'),
            apiRequest('/api/portal/trainer/programs')
        ]);
        state.trainerPortal = data;
        state.programs = programs || [];
        state.trainerPrograms = trainerPrograms || [];

        document.getElementById('navMyMembersCount').textContent = (data.members || []).length;
        renderTrainerPortalDashboard(data);
        renderTrainerMembersTable();
        renderProgramsView();
        populateTrainerOwnProfileForm(data.trainer);
    } catch (err) {
        if (err.authError) {
            showAuthScreen();
        } else {
            showToast('Antrenör Paneli Hatası', err.message, 'error');
        }
    }
}

function renderTrainerPortalDashboard(data) {
    const t = data.trainer;
    const members = data.members || [];
    const expInfo = getExperienceBadgeInfo(t.experienceYears);
    const occPct = Math.min(100, t.occupancyRate || 0);

    document.getElementById('trainerHeroCard').innerHTML = `
        <div class="portal-hero-left">
            ${renderAvatarHtml(t)}
            <div>
                <div class="portal-hero-title">Hoş geldiniz, ${escapeHtml(t.fullName)}</div>
                <p class="panel-desc">${escapeHtml(t.specialty)} • ${escapeHtml(t.phone)}</p>
                <div class="portal-hero-badges">
                    <span class="badge ${expInfo.cls}">${escapeHtml(expInfo.text)}</span>
                    <span class="badge ${t.gender === 'KADIN' ? 'badge-female' : 'badge-male'}">${t.gender === 'KADIN' ? 'Kadın Antrenör' : 'Erkek Antrenör'}</span>
                    <span class="badge badge-info">Doluluk: ${t.currentMemberCount} / ${t.maxCapacity} (%${occPct})</span>
                </div>
            </div>
        </div>
        <button class="btn btn-secondary btn-sm" onclick="switchView('trainer-profile')">Profili Düzenle</button>
    `;

    document.getElementById('tpTotalMembers').textContent = members.length;
    document.getElementById('tpCapacityHint').textContent = `${t.currentMemberCount} / ${t.maxCapacity} kapasite (${t.remainingCapacity} boş)`;
    document.getElementById('tpGenderSplit').textContent = `${data.femaleCount} / ${data.maleCount}`;
    document.getElementById('tpExpiringCount').textContent = data.expiringCount;

    const quickList = document.getElementById('tpQuickMembersList');
    if (members.length === 0) {
        quickList.innerHTML = `<p class="cell-sub">Henüz size atanmış sporcu bulunmuyor.</p>`;
    } else {
        quickList.innerHTML = members.slice(0, 6).map(m => `
            <div class="expiring-card">
                <div class="member-cell">
                    ${renderAvatarHtml(m)}
                    <div>
                        <strong>${escapeHtml(m.fullName)}</strong>
                        <span>VKİ ${Number(m.bmi).toFixed(1)} (${escapeHtml(m.bmiCategoryLabel)}) • ${m.remainingDays >= 0 ? `${m.remainingDays} gün kaldı` : 'Süresi doldu'}</span>
                    </div>
                </div>
                <div class="action-group">
                    <button class="btn btn-secondary btn-xs" onclick="openMemberProgramModal(${m.id}, true)">Gör</button>
                    <button class="btn btn-primary btn-xs" onclick="openTrainerProgramEditor({ mode: 'member', memberId: ${m.id} })">Düzenle</button>
                </div>
            </div>
        `).join('');
    }
}

function setTpGenderFilter(gender) {
    state.tpGenderFilter = gender;
    document.querySelectorAll('#tpGenderTabs .filter-tab').forEach(btn => {
        btn.classList.toggle('active', btn.dataset.gender === gender);
    });
    renderTrainerMembersTable();
}

function renderTrainerMembersTable() {
    const members = state.trainerPortal?.members || [];
    const search = (document.getElementById('tpSearchInput')?.value || '').trim().toLowerCase();

    const filtered = members.filter(m => {
        if (state.tpGenderFilter !== 'ALL' && m.gender !== state.tpGenderFilter) return false;
        if (search && !`${m.fullName} ${m.phone}`.toLowerCase().includes(search)) return false;
        return true;
    });

    const tbody = document.getElementById('tpMembersTableBody');
    const emptyEl = document.getElementById('tpMembersEmpty');

    if (filtered.length === 0) {
        tbody.innerHTML = '';
        emptyEl.classList.remove('hidden');
        return;
    }

    emptyEl.classList.add('hidden');
    tbody.innerHTML = filtered.map(m => {
        const bmiCls = getBmiBadgeClass(m.bmiCategory);
        const remBadge = getRemainingDaysBadge(m.remainingDays, m.membershipStatus);
        const notePreview = m.trainerNote
            ? `<span class="cell-sub" style="color:#d8b4fe;">${escapeHtml(m.trainerNote.length > 65 ? m.trainerNote.slice(0, 65) + '…' : m.trainerNote)}</span>`
            : `<span class="cell-sub">Not eklenmemiş</span>`;

        return `
            <tr>
                <td>
                    <div class="member-cell">
                        ${renderAvatarHtml(m)}
                        <div>
                            <span class="cell-title">${escapeHtml(m.fullName)}</span>
                            <span class="cell-sub">${m.age ?? '-'} yaş • ${escapeHtml(m.phone)}</span>
                        </div>
                    </div>
                </td>
                <td>
                    <span class="cell-title">${m.heightCm} cm / ${m.weightKg} kg</span>
                    <div style="margin-top:4px;display:flex;gap:6px;flex-wrap:wrap;align-items:center;">
                        <span class="badge ${bmiCls}">VKİ ${Number(m.bmi).toFixed(1)} • ${escapeHtml(m.bmiCategoryLabel)}</span>
                        ${m.hasCustomProgram ? `<span class="badge badge-purple">✨ Özel Program</span>` : ''}
                    </div>
                </td>
                <td>
                    ${remBadge}
                    <div class="cell-sub" style="margin-top:4px;">Bitiş: ${formatDate(m.expirationDate)}</div>
                </td>
                <td>${notePreview}</td>
                <td class="text-right">
                    <div class="action-group">
                        <button class="btn btn-secondary btn-xs" onclick="openMemberProgramModal(${m.id}, true)">Programı Gör</button>
                        <button class="btn btn-primary btn-xs" onclick="openTrainerProgramEditor({ mode: 'member', memberId: ${m.id} })">Programı Düzenle</button>
                        <button class="btn btn-ghost btn-xs" onclick="openTrainerMeasureModal(${m.id})">Ölçüm & Not</button>
                    </div>
                </td>
            </tr>
        `;
    }).join('');
}

function openTrainerMeasureModal(memberId) {
    const m = (state.trainerPortal?.members || []).find(x => x.id === memberId);
    if (!m) return;
    document.getElementById('tmMemberId').value = m.id;
    document.getElementById('tmModalTitle').textContent = `${m.fullName} — Ölçüm & Not`;
    document.getElementById('tmHeightCm').value = m.heightCm;
    document.getElementById('tmWeightKg').value = m.weightKg;
    document.getElementById('tmNote').value = m.trainerNote || '';
    openModal('trainerMeasureModal');
}

async function submitTrainerMeasurements(event) {
    event.preventDefault();
    const memberId = document.getElementById('tmMemberId').value;
    const payload = {
        heightCm: parseFloat(document.getElementById('tmHeightCm').value),
        weightKg: parseFloat(document.getElementById('tmWeightKg').value),
        trainerNote: document.getElementById('tmNote').value
    };
    try {
        const res = await apiRequest(`/api/portal/trainer/members/${memberId}/measurements`, {
            method: 'PUT',
            body: JSON.stringify(payload)
        });
        closeModal('trainerMeasureModal');
        showToast('Güncellendi', res.message || 'Ölçümler ve antrenör notu kaydedildi.', 'success');
        await loadTrainerPortalData();
    } catch (err) {
        showToast('Hata', err.message, 'error');
    }
}

function populateTrainerOwnProfileForm(trainer) {
    if (!trainer) return;
    document.getElementById('tpPhone').value = trainer.phone || '';
    document.getElementById('tpSpecialty').value = trainer.specialty || '';
    setPortalPhotoPreview('tp', trainer.photoData || '', getInitials(trainer.firstName, trainer.lastName));
}

async function submitTrainerOwnProfile(event) {
    event.preventDefault();
    const payload = {
        phone: document.getElementById('tpPhone').value.trim(),
        specialty: document.getElementById('tpSpecialty').value.trim(),
        photoData: document.getElementById('tpPhotoData').value || ''
    };
    try {
        const res = await apiRequest('/api/portal/trainer/profile', {
            method: 'PUT',
            body: JSON.stringify(payload)
        });
        if (res.user) {
            state.currentUser = res.user;
            renderSessionSidebar(res.user);
        }
        showToast('Profil Güncellendi', res.message, 'success');
        await loadTrainerPortalData();
    } catch (err) {
        showToast('Güncelleme Hatası', err.message, 'error');
    }
}

// ==================== MEMBER PORTAL DATA & RENDER ====================

async function loadMemberPortalData() {
    try {
        const [data, trainers] = await Promise.all([
            apiRequest('/api/portal/member/overview'),
            apiRequest('/api/portal/member/trainers')
        ]);
        state.memberPortal = data;
        state.memberTrainers = trainers || [];
        renderMemberPortalOverview(data);
        renderMemberPortalProgram(data.programDetail);
        renderMemberTrainersView();
        populateMemberOwnProfileForm(data.member);
        renderMemberCampaignsPage();
    } catch (err) {
        if (err.authError) {
            showAuthScreen();
        } else {
            showToast('Üye Paneli Hatası', err.message, 'error');
        }
    }
}

function renderMemberPortalOverview(data) {
    const m = data.member;
    const t = data.assignedTrainer;
    const bmiCls = getBmiBadgeClass(m.bmiCategory);
    const remBadge = getRemainingDaysBadge(m.remainingDays, m.membershipStatus);
    const progressPct = Math.min(100, Math.max(0, m.membershipProgressPercent || 0));
    const fillCls = m.remainingDays < 0 ? 'fill-high' : m.remainingDays <= 14 ? 'fill-mid' : 'fill-low';

    document.getElementById('mpHeroSection').innerHTML = `
        <div class="portal-hero-left">
            ${renderAvatarHtml(m)}
            <div>
                <div class="portal-hero-title">Merhaba, ${escapeHtml(m.fullName)}!</div>
                <p class="panel-desc">${m.age ?? '-'} yaş • ${m.heightCm} cm / ${m.weightKg} kg • ${escapeHtml(m.phone)}</p>
                <div class="portal-hero-badges">
                    <span class="badge ${bmiCls}">VKİ ${Number(m.bmi).toFixed(1)} • ${escapeHtml(m.bmiCategoryLabel)}</span>
                    <span class="badge badge-purple">${escapeHtml(m.campaignName || 'Standart Üyelik')}</span>
                    ${remBadge}
                </div>
            </div>
        </div>
        <button class="btn btn-primary btn-sm" onclick="switchView('member-program')">Programımı Aç →</button>
    `;

    // Live Countdown Card
    const durText = m.bonusMonths > 0
        ? `${m.membershipMonths}+${m.bonusMonths} Ay (${m.totalMonths} Ay)`
        : `${m.membershipMonths} Ay`;

    document.getElementById('mpCountdownCard').innerHTML = `
        <div class="panel-header">
            <div>
                <h3>Canlı Üyelik Süresi</h3>
                <p class="panel-desc">Gerçek takvim gününe göre her gün otomatik güncellenir</p>
            </div>
            ${remBadge}
        </div>
        <div style="display:flex;align-items:baseline;gap:10px;margin-bottom:14px;">
            <span class="countdown-big-number">${m.remainingDays >= 0 ? m.remainingDays : 0}</span>
            <span class="cell-sub" style="font-size:0.95rem;">gün kaldı (${m.elapsedDays} / ${m.totalMembershipDays} gün tamamlandı)</span>
        </div>
        <div class="progress-track" style="height:12px;">
            <div class="progress-fill ${fillCls}" style="width:${progressPct}%"></div>
        </div>
        <div class="countdown-grid">
            <div class="countdown-stat">
                <span>Paket & Ücret</span>
                <strong>${durText} • ${formatCurrency(m.finalPrice)}</strong>
            </div>
            <div class="countdown-stat">
                <span>Başlangıç</span>
                <strong>${formatDate(m.registrationDate)}</strong>
            </div>
            <div class="countdown-stat">
                <span>Bitiş Tarihi</span>
                <strong>${formatDate(m.expirationDate)}</strong>
            </div>
        </div>
        <div style="margin-top:14px;display:flex;align-items:center;justify-content:space-between;gap:10px;flex-wrap:wrap;">
            <div>${renderPaymentMethodBadge(m.lastPaymentMethod)}</div>
            <button type="button" class="btn btn-secondary btn-xs" onclick="switchView('member-campaigns')">Paketi Yükselt / Değiştir →</button>
        </div>
    `;

    // Assigned Trainer Card
    if (t) {
        const expInfo = getExperienceBadgeInfo(t.experienceYears);
        document.getElementById('mpTrainerCard').innerHTML = `
            <div class="panel-header">
                <div>
                    <h3>Atanmış Antrenörünüz</h3>
                    <p class="panel-desc">Size özel takip ve antrenman desteğiniz</p>
                </div>
                <span class="badge ${expInfo.cls}">${escapeHtml(expInfo.text)}</span>
            </div>
            <div class="member-cell" style="margin-bottom:16px;">
                ${renderAvatarHtml(t)}
                <div>
                    <span class="cell-title" style="font-size:1.05rem;">${escapeHtml(t.fullName)}</span>
                    <span class="cell-sub">${t.gender === 'KADIN' ? 'Kadın Antrenör' : 'Erkek Antrenör'} • ${t.age ?? '-'} yaş</span>
                </div>
            </div>
            <div class="trainer-details">
                <div class="trainer-detail-row">
                    <span>Uzmanlık Alanı</span>
                    <span class="badge badge-orange">${escapeHtml(t.specialty)}</span>
                </div>
                <div class="trainer-detail-row">
                    <span>İletişim Telefonu</span>
                    <strong style="color:#fff;">${escapeHtml(t.phone)}</strong>
                </div>
            </div>
            <div style="margin-top:16px;display:flex;justify-content:flex-end;">
                <button type="button" class="btn btn-secondary btn-xs" onclick="switchView('member-trainers')">Antrenör Değiştir →</button>
            </div>
        `;
    } else {
        document.getElementById('mpTrainerCard').innerHTML = `
            <div class="panel-header">
                <div>
                    <h3>Atanmış Antrenörünüz</h3>
                    <p class="panel-desc">Henüz müsait antrenör ataması yapılmamış</p>
                </div>
            </div>
            <p class="cell-sub" style="margin-bottom:14px;">Dilerseniz müsait antrenörlerimiz arasından hemen kendiniz seçim yapabilirsiniz.</p>
            <button type="button" class="btn btn-primary btn-xs" onclick="switchView('member-trainers')">Antrenör Seç →</button>
        `;
    }

    // Trainer Personal Note
    const noteBox = document.getElementById('mpTrainerNoteBox');
    if (m.trainerNote && m.trainerNote.trim()) {
        noteBox.classList.remove('hidden');
        noteBox.innerHTML = `
            <div class="trainer-note-highlight">
                <h4>📝 Antrenörünüzden Size Özel Not (${escapeHtml(m.trainerName || 'Antrenör')})</h4>
                <p>${escapeHtml(m.trainerNote)}</p>
            </div>
        `;
    } else {
        noteBox.classList.add('hidden');
    }
}

function renderMemberPortalProgram(detail) {
    const container = document.getElementById('mpProgramContent');
    if (!detail) {
        container.innerHTML = `<p class="cell-sub">Program bilgisi bulunamadı.</p>`;
        return;
    }
    container.innerHTML = buildPersonalizedProgramBodyHtml(detail);
}

function populateMemberOwnProfileForm(m) {
    if (!m) return;
    document.getElementById('mpPhone').value = m.phone || '';
    document.getElementById('mpHeightCm').value = m.heightCm || '';
    document.getElementById('mpWeightKg').value = m.weightKg || '';
    setPortalPhotoPreview('mp', m.photoData || '', getInitials(m.firstName, m.lastName));
}

async function submitMemberOwnProfile(event) {
    event.preventDefault();
    const payload = {
        phone: document.getElementById('mpPhone').value.trim(),
        heightCm: parseFloat(document.getElementById('mpHeightCm').value),
        weightKg: parseFloat(document.getElementById('mpWeightKg').value),
        photoData: document.getElementById('mpPhotoData').value || ''
    };
    try {
        const res = await apiRequest('/api/portal/member/profile', {
            method: 'PUT',
            body: JSON.stringify(payload)
        });
        if (res.user) {
            state.currentUser = res.user;
            renderSessionSidebar(res.user);
        }
        showToast('Ölçümler Güncellendi', res.message, 'success');
        await loadMemberPortalData();
    } catch (err) {
        showToast('Güncelleme Hatası', err.message, 'error');
    }
}

function renderMemberCampaignsPage() {
    const m = state.memberPortal?.member;
    const basePrices = state.pricing.basePrices || { 1: 1500, 3: 4000, 6: 7200, 12: 12600 };

    const currentCode = (m?.campaignCode || 'STANDARD').toUpperCase();
    const currentMonths = Number(m?.membershipMonths || 0);
    const currentTotalMonths = Number(m?.totalMonths || currentMonths);
    const currentPrice = Number(m?.finalPrice || 0);
    const isExpired = Boolean(m?.expired);

    // Sync default dropdown durations for variable campaigns if member currently uses one
    if (m && (currentCode === 'STUDENT' || currentCode === 'EARLY_BIRD') && [1, 3, 6, 12].includes(currentMonths)) {
        if (!state.campaignSelectedMonths._initializedForMember) {
            state.campaignSelectedMonths[currentCode] = currentMonths;
            state.campaignSelectedMonths._initializedForMember = true;
        }
    }

    // 1. Active Package Banner
    const bannerEl = document.getElementById('mpActivePackageBanner');
    if (bannerEl && m) {
        const durText = m.bonusMonths > 0
            ? `${m.membershipMonths}+${m.bonusMonths} Ay (${m.totalMonths} Ay)`
            : `${m.membershipMonths} Ay`;
        bannerEl.innerHTML = `
            <div class="active-pkg-left">
                <div class="active-pkg-icon">⭐</div>
                <div>
                    <div style="display:flex;align-items:center;gap:8px;flex-wrap:wrap;">
                        <span class="badge badge-success">✓ Mevcut Paketiniz</span>
                        ${getRemainingDaysBadge(m.remainingDays, m.membershipStatus)}
                    </div>
                    <h3 style="margin-top:6px;font-size:1.12rem;">${escapeHtml(m.campaignName || 'Standart Üyelik')} (${durText})</h3>
                    <span class="cell-sub">Başlangıç: ${formatDate(m.registrationDate)} • Bitiş: ${formatDate(m.expirationDate)}</span>
                </div>
            </div>
            <div class="active-pkg-meta">
                <div class="active-pkg-stat">
                    <span>Paket Tutarı</span>
                    <strong style="color:#86efac;">${formatCurrency(m.finalPrice)}</strong>
                </div>
                <div class="active-pkg-stat">
                    <span>Son Ödeme Türü</span>
                    <div style="margin-top:3px;">${renderPaymentMethodBadge(m.lastPaymentMethod)}</div>
                </div>
            </div>
        `;
    }

    // Helper to evaluate relation to member's current package
    function evaluatePackageAction(targetMonths, targetCode) {
        const calc = calculateLocalPricing(targetMonths, targetCode);
        const isCurrent = Boolean(m) && !isExpired && currentCode === targetCode && currentMonths === calc.paidMonths;
        if (isCurrent) {
            return { calc, isCurrent: true, action: 'CURRENT' };
        }
        const isUpgrade = calc.finalPrice > currentPrice
            || (calc.finalPrice === currentPrice && calc.totalMonths > currentTotalMonths);
        return { calc, isCurrent: false, action: isUpgrade ? 'UPGRADE' : 'DOWNGRADE' };
    }

    // 2. Standard Packages Grid (1, 3, 6, 12 Months)
    const priceGrid = document.getElementById('mpBasePricesGrid');
    const monthsList = [1, 3, 6, 12];
    if (priceGrid) {
        priceGrid.innerHTML = monthsList.map(mo => {
            const p = Number(basePrices[mo] ?? basePrices[String(mo)] ?? 0);
            const perMonth = Math.round(p / mo);
            const evalRes = evaluatePackageAction(mo, 'STANDARD');

            const topBadge = evalRes.isCurrent
                ? `<span class="badge badge-success">✓ Mevcut Paketiniz</span>`
                : `<span class="badge badge-neutral">Standart</span>`;

            let actionHtml;
            let cardClickAttr = '';
            if (evalRes.isCurrent) {
                actionHtml = `<div class="current-pkg-indicator">✓ Mevcut Paketiniz</div>`;
            } else if (evalRes.action === 'UPGRADE') {
                cardClickAttr = `onclick="openPackageChangePayment(${mo}, 'STANDARD')"`;
                actionHtml = `<button type="button" class="btn btn-upgrade btn-sm" onclick="event.stopPropagation(); openPackageChangePayment(${mo}, 'STANDARD')">↑ Paketi Yükselt</button>`;
            } else {
                cardClickAttr = `onclick="openPackageChangePayment(${mo}, 'STANDARD')"`;
                actionHtml = `<button type="button" class="btn btn-downgrade btn-sm" onclick="event.stopPropagation(); openPackageChangePayment(${mo}, 'STANDARD')">↓ Paketi Düşür</button>`;
            }

            return `
                <div class="package-card ${evalRes.isCurrent ? 'is-current' : 'clickable'}" ${cardClickAttr}>
                    <div class="package-card-top">
                        <div class="kpi-icon orange"><strong>${mo}A</strong></div>
                        ${topBadge}
                    </div>
                    <div>
                        <span class="kpi-label">${mo} Aylık Standart Paket</span>
                        <div class="package-price-row" style="margin-top:4px;">
                            <span class="package-price-big">${formatCurrency(p)}</span>
                        </div>
                        <span class="kpi-hint">Aylık ~${formatCurrency(perMonth)} • Sınırsız giriş</span>
                    </div>
                    <div class="package-card-footer">
                        ${actionHtml}
                    </div>
                </div>
            `;
        }).join('');
    }

    // 3. Campaign Packages Grid
    const campGrid = document.getElementById('mpCampaignsGrid');
    const campaigns = (state.pricing.campaigns || []).filter(c => c.code !== 'STANDARD');
    if (campGrid) {
        campGrid.innerHTML = campaigns.map(c => {
            const isFixed = c.fixedMonths !== null && c.fixedMonths !== undefined;
            const selectedMo = isFixed ? Number(c.fixedMonths) : Number(state.campaignSelectedMonths[c.code] || 3);
            const evalRes = evaluatePackageAction(selectedMo, c.code);
            const calc = evalRes.calc;

            const topRightBadge = evalRes.isCurrent
                ? `<span class="badge badge-success">✓ Mevcut Paketiniz</span>`
                : `<span class="badge badge-orange">${escapeHtml(c.badge)}</span>`;

            const durationSelectorHtml = !isFixed ? `
                <div class="campaign-duration-row" onclick="event.stopPropagation()">
                    <label for="campDur-${escapeAttr(c.code)}">Süre Seçimi</label>
                    <select id="campDur-${escapeAttr(c.code)}" class="campaign-duration-select"
                            onclick="event.stopPropagation()"
                            onchange="event.stopPropagation(); onCampaignDurationChange('${escapeAttr(c.code)}', this.value)">
                        ${[1, 3, 6, 12].map(mo => `<option value="${mo}" ${mo === selectedMo ? 'selected' : ''}>${mo} Ay</option>`).join('')}
                    </select>
                </div>
            ` : `
                <div class="trainer-detail-row">
                    <span>Toplam Süre</span>
                    <strong style="color:#fff;">${calc.paidMonths}+${calc.bonusMonths} Ay (${calc.totalMonths} Ay)</strong>
                </div>
            `;

            let actionHtml;
            let cardClickAttr = '';
            if (evalRes.isCurrent) {
                actionHtml = `<div class="current-pkg-indicator">✓ Mevcut Paketiniz</div>`;
            } else if (evalRes.action === 'UPGRADE') {
                cardClickAttr = `onclick="openPackageChangePayment(${selectedMo}, '${escapeAttr(c.code)}')"`;
                actionHtml = `<button type="button" class="btn btn-upgrade btn-sm" onclick="event.stopPropagation(); openPackageChangePayment(${selectedMo}, '${escapeAttr(c.code)}')">↑ Paketi Yükselt</button>`;
            } else {
                cardClickAttr = `onclick="openPackageChangePayment(${selectedMo}, '${escapeAttr(c.code)}')"`;
                actionHtml = `<button type="button" class="btn btn-downgrade btn-sm" onclick="event.stopPropagation(); openPackageChangePayment(${selectedMo}, '${escapeAttr(c.code)}')">↓ Paketi Düşür</button>`;
            }

            return `
                <div class="trainer-card ${evalRes.isCurrent ? 'is-current' : 'clickable'}" ${cardClickAttr}>
                    <div class="trainer-card-head">
                        <strong style="font-size:1rem;">${escapeHtml(c.name)}</strong>
                        ${topRightBadge}
                    </div>
                    <p class="cell-sub" style="font-size:0.86rem;">${escapeHtml(c.description)}</p>
                    <div class="trainer-details">
                        ${durationSelectorHtml}
                        ${c.bonusMonths > 0 ? `<div class="trainer-detail-row"><span>Hediye Süre</span><span class="badge badge-success">+${c.bonusMonths} Ay Bedava</span></div>` : ''}
                        ${c.discountPercent > 0 ? `<div class="trainer-detail-row"><span>İndirim Oranı</span><span class="badge badge-purple">%${c.discountPercent} İndirim</span></div>` : ''}
                        <div class="trainer-detail-row">
                            <span>Kampanya Tutarı</span>
                            <div class="price-display">
                                ${calc.discountAmount > 0 ? `<span class="price-strike">${formatCurrency(calc.basePrice)}</span>` : ''}
                                <strong class="price-final" style="font-size:1.1rem;">${formatCurrency(calc.finalPrice)}</strong>
                            </div>
                        </div>
                    </div>
                    <div class="package-card-footer">
                        ${actionHtml}
                    </div>
                </div>
            `;
        }).join('');
    }
}

function onCampaignDurationChange(code, monthsVal) {
    state.campaignSelectedMonths[code] = parseInt(monthsVal, 10) || 3;
    renderMemberCampaignsPage();
}

// ==================== SIMULATED PAYMENT MODAL (CARD & CASH) ====================

function openPackageChangePayment(months, campaignCode) {
    const m = state.memberPortal?.member;
    if (!m) return;

    const calc = calculateLocalPricing(months, campaignCode);
    const campObj = (state.pricing.campaigns || []).find(c => c.code === campaignCode);
    const campName = campObj ? campObj.name : 'Standart Üyelik';
    const durLabel = calc.bonusMonths > 0
        ? `${calc.paidMonths}+${calc.bonusMonths} Ay (${calc.totalMonths} Ay)`
        : `${calc.paidMonths} Ay`;

    const currentPrice = Number(m.finalPrice || 0);
    const currentTotalMonths = Number(m.totalMonths || m.membershipMonths || 0);
    const isUpgrade = calc.finalPrice > currentPrice
        || (calc.finalPrice === currentPrice && calc.totalMonths > currentTotalMonths);

    openSimulatedPaymentModal({
        mode: 'CHANGE_PACKAGE',
        membershipMonths: calc.paidMonths,
        campaignCode,
        packageName: `${durLabel} — ${campName}`,
        packageMeta: `${calc.label} • Yeni dönem bugün başlar`,
        amount: calc.finalPrice,
        actionType: isUpgrade ? 'UPGRADE' : 'DOWNGRADE'
    });
}

function openSimulatedPaymentModal(context) {
    state.paymentContext = context;
    state.paymentProcessing = false;

    const form = document.getElementById('paymentForm');
    if (form) form.reset();

    const typeBadge = document.getElementById('paySummaryTypeBadge');
    const titleEl = document.getElementById('payModalTitle');
    if (context.actionType === 'UPGRADE') {
        titleEl.textContent = 'Paket Yükseltme — Ödeme';
        typeBadge.className = 'badge badge-success';
        typeBadge.textContent = '↑ Paket Yükseltme';
    } else if (context.actionType === 'DOWNGRADE') {
        titleEl.textContent = 'Paket Düşürme — Ödeme';
        typeBadge.className = 'badge badge-warning';
        typeBadge.textContent = '↓ Paket Düşürme';
    } else {
        titleEl.textContent = 'Yeni Üyelik — Ödeme';
        typeBadge.className = 'badge badge-info';
        typeBadge.textContent = '✨ Yeni Kayıt';
    }

    document.getElementById('paySummaryPkgName').textContent = context.packageName;
    document.getElementById('paySummaryPkgMeta').textContent = context.packageMeta || '';
    document.getElementById('paySummaryAmount').textContent = formatCurrency(context.amount);

    // Pre-fill cardholder name with member name if available
    const defaultHolder = context.mode === 'SELF_REGISTER'
        ? `${context.selfRegisterPayload?.firstName || ''} ${context.selfRegisterPayload?.lastName || ''}`.trim()
        : (state.memberPortal?.member?.fullName || '');
    const holderEl = document.getElementById('payCardHolder');
    if (holderEl && defaultHolder) {
        holderEl.value = defaultHolder.toLocaleUpperCase('tr-TR');
    }

    setPaymentProcessingUI(false);
    state.selectedPaymentMethod = 'CARD';
    const submitBtn = document.getElementById('paySubmitBtn');
    if (submitBtn) submitBtn.textContent = 'Ödemeyi Tamamla';
    updateVirtualCardPreview();
    openModal('paymentModal');
}

function closePaymentModal() {
    if (state.paymentProcessing) return;
    closeModal('paymentModal');
    state.paymentContext = null;
}

function selectPaymentMethod() {
    state.selectedPaymentMethod = 'CARD';
}

function formatCardNumberInput(input) {
    const digits = input.value.replace(/\D/g, '').slice(0, 16);
    input.value = digits.replace(/(\d{4})(?=\d)/g, '$1 ');
    updateVirtualCardPreview();
}

function formatCardExpiryInput(input) {
    let digits = input.value.replace(/\D/g, '').slice(0, 4);
    if (digits.length >= 3) {
        digits = digits.slice(0, 2) + '/' + digits.slice(2);
    }
    input.value = digits;
    updateVirtualCardPreview();
}

function updateVirtualCardPreview() {
    const holder = (document.getElementById('payCardHolder')?.value || '').trim();
    const rawNum = (document.getElementById('payCardNumber')?.value || '').replace(/\D/g, '');
    const expiry = (document.getElementById('payCardExpiry')?.value || '').trim();

    document.getElementById('vcHolderPreview').textContent = holder ? holder.toLocaleUpperCase('tr-TR') : 'AD SOYAD';
    if (rawNum.length > 0) {
        const padded = rawNum.padEnd(16, '•');
        document.getElementById('vcNumberPreview').textContent = padded.replace(/(.{4})(?=.)/g, '$1 ');
    } else {
        document.getElementById('vcNumberPreview').textContent = '•••• •••• •••• ••••';
    }
    document.getElementById('vcExpiryPreview').textContent = expiry || 'AA/YY';
}

function setPaymentProcessingUI(processing) {
    state.paymentProcessing = processing;
    const overlay = document.getElementById('payProcessingOverlay');
    const submitBtn = document.getElementById('paySubmitBtn');
    const cancelBtn = document.getElementById('payCancelBtn');
    const closeBtn = document.getElementById('payCloseBtn');

    if (overlay) overlay.classList.toggle('hidden', !processing);
    if (submitBtn) submitBtn.disabled = processing;
    if (cancelBtn) cancelBtn.disabled = processing;
    if (closeBtn) closeBtn.disabled = processing;
}

async function submitSimulatedPayment(event) {
    event.preventDefault();
    if (state.paymentProcessing || !state.paymentContext) return;

    const method = 'CARD';
    const cardHolderName = (document.getElementById('payCardHolder').value || '').trim();
    const cardNumber = (document.getElementById('payCardNumber').value || '').replace(/\D/g, '');
    const cardExpiry = (document.getElementById('payCardExpiry').value || '').trim();
    const cardCvv = (document.getElementById('payCardCvv').value || '').replace(/\D/g, '');

    if (cardHolderName.length < 3) {
        return showToast('Eksik Bilgi', 'Lütfen kart üzerindeki ismi eksiksiz girin.', 'warning');
    }
    if (cardNumber.length !== 16) {
        return showToast('Geçersiz Kart Numarası', 'Kart numarası 16 haneli olmalıdır.', 'warning');
    }
    if (!/^(0[1-9]|1[0-2])\/\d{2}$/.test(cardExpiry)) {
        return showToast('Geçersiz Tarih', 'Son kullanma tarihini AA/YY formatında girin (Örn: 08/28).', 'warning');
    }
    if (cardCvv.length < 3 || cardCvv.length > 4) {
        return showToast('Geçersiz CVV', 'CVV güvenlik kodu 3 veya 4 haneli olmalıdır.', 'warning');
    }

    const ctx = state.paymentContext;

    try {
        setPaymentProcessingUI(true);
        await new Promise(resolve => setTimeout(resolve, 1600));

        if (ctx.mode === 'CHANGE_PACKAGE') {
            const res = await apiRequest('/api/portal/member/change-package', {
                method: 'POST',
                body: JSON.stringify({
                    membershipMonths: ctx.membershipMonths,
                    campaignCode: ctx.campaignCode,
                    paymentMethod: method,
                    cardHolderName,
                    cardNumber,
                    cardExpiry,
                    cardCvv
                })
            });
            setPaymentProcessingUI(false);
            closeModal('paymentModal');
            state.paymentContext = null;
            showToast('Ödeme Alındı / Ödendi!', res.message || 'Kart ödemeniz onaylandı, yeni paketiniz aktif edildi.', 'success', 6000);
            await loadMemberPortalData();
        } else if (ctx.mode === 'SELF_REGISTER') {
            const regPayload = {
                ...ctx.selfRegisterPayload,
                paymentMethod: method,
                cardHolderName,
                cardNumber,
                cardExpiry,
                cardCvv
            };
            const res = await apiRequest('/api/auth/register-member', {
                method: 'POST',
                body: JSON.stringify(regPayload)
            });
            setPaymentProcessingUI(false);
            closeModal('paymentModal');
            closeModal('memberModal');
            state.paymentContext = null;
            showToast('Ödeme Alındı / Ödendi!', res.assignmentMessage || 'Üyeliğiniz oluşturuldu ve kart ödemeniz onaylandı.', 'success', 6500);
            await enterAuthenticatedApp(res.user);
        }
    } catch (err) {
        setPaymentProcessingUI(false);
        showToast('Ödeme İşlemi Başarısız', err.message, 'error');
    }
}

// ==================== MEMBER PORTAL: CHANGE TRAINER ====================

function setMpTrainerGenderFilter(gender) {
    state.mpTrainerGenderFilter = gender;
    document.querySelectorAll('#mpTrainerGenderTabs .filter-tab').forEach(btn => {
        btn.classList.toggle('active', btn.dataset.gender === gender);
    });
    renderMemberTrainersGrid();
}

function renderMemberTrainersView() {
    const banner = document.getElementById('mpCurrentTrainerBanner');
    const assigned = state.memberPortal?.assignedTrainer;

    if (banner) {
        if (assigned) {
            const expInfo = getExperienceBadgeInfo(assigned.experienceYears);
            banner.innerHTML = `
                <div class="member-cell">
                    ${renderAvatarHtml(assigned)}
                    <div>
                        <span class="badge badge-success" style="margin-bottom:6px;">✓ Mevcut Antrenörünüz</span>
                        <div class="cell-title" style="font-size:1.1rem;">${escapeHtml(assigned.fullName)}</div>
                        <span class="cell-sub">${escapeHtml(assigned.specialty)} • ${escapeHtml(expInfo.text)} • ${escapeHtml(assigned.phone)}</span>
                    </div>
                </div>
                <span class="badge ${assigned.gender === 'KADIN' ? 'badge-female' : 'badge-male'}">
                    ${assigned.gender === 'KADIN' ? 'Kadın Antrenör' : 'Erkek Antrenör'}
                </span>
            `;
        } else {
            banner.innerHTML = `
                <div>
                    <span class="badge badge-warning" style="margin-bottom:6px;">Antrenör Atanmamış</span>
                    <div class="cell-title">Aşağıdaki müsait antrenörlerimizden dilediğinizi seçebilirsiniz.</div>
                </div>
            `;
        }
    }

    renderMemberTrainersGrid();
}

function renderMemberTrainersGrid() {
    const grid = document.getElementById('mpTrainersGrid');
    if (!grid) return;

    const currentTrainerId = state.memberPortal?.member?.trainerId || null;
    const search = (document.getElementById('mpTrainerSearchInput')?.value || '').trim().toLowerCase();

    const list = (state.memberTrainers || []).filter(t => {
        if (state.mpTrainerGenderFilter !== 'ALL' && t.gender !== state.mpTrainerGenderFilter) return false;
        if (search && !`${t.fullName} ${t.specialty}`.toLowerCase().includes(search)) return false;
        return true;
    });

    if (list.length === 0) {
        grid.innerHTML = `
            <div class="panel empty-state" style="grid-column:1/-1;">
                <div class="empty-icon">🏋️</div>
                <h4>Aramanıza uygun antrenör bulunamadı</h4>
                <p>Farklı bir filtre veya arama kelimesi deneyebilirsiniz.</p>
            </div>
        `;
        return;
    }

    grid.innerHTML = list.map(t => {
        const isCurrent = currentTrainerId !== null && t.id === currentTrainerId;
        const isFemale = t.gender === 'KADIN';
        const expInfo = getExperienceBadgeInfo(t.experienceYears);
        const pct = Math.min(100, t.occupancyRate || 0);
        const fillClass = pct >= 90 ? 'fill-high' : pct >= 65 ? 'fill-mid' : 'fill-low';

        let actionHtml;
        if (isCurrent) {
            actionHtml = `<div class="current-pkg-indicator">✓ Mevcut Antrenörünüz</div>`;
        } else if (!t.available) {
            actionHtml = `<button type="button" class="btn btn-ghost" style="width:100%;opacity:0.55;cursor:not-allowed;" disabled>Kapasite Dolu (${t.currentMemberCount}/${t.maxCapacity})</button>`;
        } else {
            actionHtml = `<button type="button" class="btn btn-primary" style="width:100%;" onclick="selectMemberTrainer(${t.id}, '${escapeAttr(t.fullName)}')">Bu Antrenörü Seç</button>`;
        }

        return `
            <div class="trainer-card ${isCurrent ? 'is-current' : ''}">
                <div class="trainer-card-top">
                    <div class="member-cell">
                        ${renderAvatarHtml(t)}
                        <div>
                            <div class="cell-title" style="font-size:1.02rem;">${escapeHtml(t.fullName)}</div>
                            <span class="cell-sub">${t.age ?? '-'} yaş • ${escapeHtml(t.phone)}</span>
                        </div>
                    </div>
                    <span class="badge ${isFemale ? 'badge-female' : 'badge-male'}">${isFemale ? 'Kadın' : 'Erkek'}</span>
                </div>

                <div style="display:flex;gap:6px;flex-wrap:wrap;margin:10px 0;">
                    <span class="badge badge-orange">${escapeHtml(t.specialty)}</span>
                    <span class="badge ${expInfo.cls}">${escapeHtml(expInfo.text)}</span>
                </div>

                <div class="capacity-box" style="margin-top:6px;">
                    <div class="capacity-header">
                        <span>Müsaitlik / Doluluk</span>
                        <strong>${t.currentMemberCount} / ${t.maxCapacity} (${t.remainingCapacity} boş)</strong>
                    </div>
                    <div class="progress-track">
                        <div class="progress-fill ${fillClass}" style="width:${pct}%"></div>
                    </div>
                </div>

                <div class="package-card-footer" style="margin-top:14px;">
                    ${actionHtml}
                </div>
            </div>
        `;
    }).join('');
}

async function selectMemberTrainer(trainerId, trainerName) {
    try {
        const res = await apiRequest('/api/portal/member/trainer', {
            method: 'PUT',
            body: JSON.stringify({ trainerId })
        });
        showToast('Antrenör Değiştirildi', res.message || `Yeni antrenörünüz: ${trainerName}`, 'success', 5500);
        await loadMemberPortalData();
    } catch (err) {
        showToast('Değişiklik Yapılamadı', err.message, 'error');
    }
}

async function submitChangePassword(event, prefix) {
    event.preventDefault();
    const currentPassword = document.getElementById(`${prefix}CurrentPass`).value;
    const newPassword = document.getElementById(`${prefix}NewPass`).value;

    try {
        const res = await apiRequest('/api/auth/change-password', {
            method: 'POST',
            body: JSON.stringify({ currentPassword, newPassword })
        });
        document.getElementById(`${prefix}CurrentPass`).value = '';
        document.getElementById(`${prefix}NewPass`).value = '';
        showToast('Şifre Güncellendi', res.message, 'success');
    } catch (err) {
        showToast('Şifre Değiştirilemedi', err.message, 'error');
    }
}

// ==================== DATABASE STATUS & CONFIG ====================

async function checkDatabaseStatus(openModalOnFailure = false) {
    try {
        const status = await apiRequest('/api/db/status');
        state.dbStatus = status;
        state.dbConnected = Boolean(status.connected);
        renderDbStatusUI(status);

        if (!state.dbConnected && openModalOnFailure) {
            openDbModal();
        }
    } catch {
        state.dbConnected = false;
    }
}

function renderDbStatusUI(status) {
    const pill = document.getElementById('dbStatusPill');
    const title = document.getElementById('dbStatusTitle');
    const sub = document.getElementById('dbStatusSub');
    const banner = document.getElementById('dbAlertBanner');
    const bannerMsg = document.getElementById('dbAlertMessage');
    const pageBadge = document.getElementById('dbPageBadge');
    const errorBox = document.getElementById('dbErrorDetailBox');
    const modalErrorBox = document.getElementById('dbModalErrorBox');
    const authWarn = document.getElementById('authDbWarning');

    pill.classList.remove('checking', 'connected', 'disconnected');
    if (status.connected) {
        pill.classList.add('connected');
        title.textContent = 'MySQL Bağlı';
        banner.classList.add('hidden');
        authWarn.classList.add('hidden');
        pageBadge.className = 'badge badge-success';
        pageBadge.textContent = '● Bağlı';
        errorBox.classList.add('hidden');
        modalErrorBox.classList.add('hidden');
    } else {
        pill.classList.add('disconnected');
        title.textContent = 'Bağlı Değil';
        banner.classList.remove('hidden');
        authWarn.classList.remove('hidden');
        const detailErr = status.lastError || status.message || 'MySQL sunucusuna bağlanılamadı.';
        bannerMsg.textContent = detailErr;
        document.getElementById('authDbWarningText').textContent = detailErr;
        pageBadge.className = 'badge badge-danger';
        pageBadge.textContent = '● Bağlı Değil';
        errorBox.textContent = detailErr;
        errorBox.classList.remove('hidden');
        modalErrorBox.textContent = detailErr;
        modalErrorBox.classList.remove('hidden');
    }

    sub.textContent = `${status.host || 'localhost'}:${status.port || 3306}/${status.databaseName || 'gym_db'}`;
    document.getElementById('currentJdbcUrl').textContent = status.url || '';

    const pairs = [
        ['dbHost', 'mDbHost', status.host || 'localhost'],
        ['dbPort', 'mDbPort', status.port || 3306],
        ['dbName', 'mDbName', status.databaseName || 'gym_db'],
        ['dbUsername', 'mDbUsername', status.username || 'root']
    ];
    pairs.forEach(([pageId, modalId, val]) => {
        const pEl = document.getElementById(pageId);
        const mEl = document.getElementById(modalId);
        if (pEl) pEl.value = val;
        if (mEl) mEl.value = val;
    });
}

function getDbPayload(source) {
    const isModal = source === 'modal';
    return {
        host: document.getElementById(isModal ? 'mDbHost' : 'dbHost').value.trim(),
        port: parseInt(document.getElementById(isModal ? 'mDbPort' : 'dbPort').value, 10) || 3306,
        databaseName: document.getElementById(isModal ? 'mDbName' : 'dbName').value.trim(),
        username: document.getElementById(isModal ? 'mDbUsername' : 'dbUsername').value.trim(),
        password: document.getElementById(isModal ? 'mDbPassword' : 'dbPassword').value
    };
}

async function testDbSettings(source) {
    const payload = getDbPayload(source);
    try {
        const res = await apiRequest('/api/db/test', {
            method: 'POST',
            body: JSON.stringify(payload)
        });
        if (res.connected) {
            showToast('Bağlantı Başarılı', res.message || 'MySQL testi başarılı!', 'success');
        } else {
            showToast('Bağlantı Başarısız', res.lastError || res.message, 'error');
        }
    } catch (err) {
        showToast('Test Hatası', err.message, 'error');
    }
}

async function saveDbSettings(event, source) {
    event.preventDefault();
    const payload = getDbPayload(source);
    try {
        const res = await apiRequest('/api/db/config', {
            method: 'POST',
            body: JSON.stringify(payload)
        });
        state.dbStatus = res;
        state.dbConnected = Boolean(res.connected);
        renderDbStatusUI(res);
        closeModal('dbSetupModal');
        showToast('Veritabanı Hazır', res.message || 'MySQL bağlantısı güncellendi.', 'success');
        if (state.currentUser?.role === 'ADMIN') {
            await loadAdminData();
        }
    } catch (err) {
        const errMsg = err.data?.lastError || err.message;
        showToast('Kaydetme Başarısız', errMsg, 'error');
        const box = document.getElementById(source === 'modal' ? 'dbModalErrorBox' : 'dbErrorDetailBox');
        if (box) {
            box.textContent = errMsg;
            box.classList.remove('hidden');
        }
    }
}

function openDbModal() {
    openModal('dbSetupModal');
}

function togglePasswordVisibility(inputId) {
    const input = document.getElementById(inputId);
    const btn = input.nextElementSibling;
    if (input.type === 'password') {
        input.type = 'text';
        btn.textContent = 'Gizle';
    } else {
        input.type = 'password';
        btn.textContent = 'Göster';
    }
}

// ==================== PHOTO UPLOAD & RESIZE (CANVAS 256x256) ====================

function compressImageFile(file, callback) {
    if (!file || !file.type.startsWith('image/')) {
        showToast('Geçersiz Dosya', 'Lütfen bir resim dosyası (JPG, PNG, WebP) seçin.', 'warning');
        return;
    }
    const reader = new FileReader();
    reader.onload = (e) => {
        const img = new Image();
        img.onload = () => {
            const size = 256;
            const canvas = document.createElement('canvas');
            canvas.width = size;
            canvas.height = size;
            const ctx = canvas.getContext('2d');
            const minDim = Math.min(img.width, img.height);
            const sx = (img.width - minDim) / 2;
            const sy = (img.height - minDim) / 2;
            ctx.drawImage(img, sx, sy, minDim, minDim, 0, 0, size, size);
            callback(canvas.toDataURL('image/jpeg', 0.82));
        };
        img.src = e.target.result;
    };
    reader.readAsDataURL(file);
}

function handlePhotoSelected(event, target) {
    const file = event.target.files?.[0];
    if (!file) return;
    compressImageFile(file, (dataUrl) => setPhotoPreview(target, dataUrl));
}

function handlePortalPhotoSelected(event, prefix) {
    const file = event.target.files?.[0];
    if (!file) return;
    compressImageFile(file, (dataUrl) => setPortalPhotoPreview(prefix, dataUrl, prefix === 'tp' ? 'AN' : 'ÜY'));
}

function setPortalPhotoPreview(prefix, dataUrl, fallbackInitials) {
    const hiddenInput = document.getElementById(`${prefix}PhotoData`);
    const previewEl = document.getElementById(`${prefix}PhotoPreview`);
    const removeBtn = document.getElementById(`${prefix}PhotoRemoveBtn`);
    hiddenInput.value = dataUrl || '';
    if (dataUrl) {
        previewEl.innerHTML = `<img src="${dataUrl}" alt="Profil Fotoğrafı">`;
        removeBtn.classList.remove('hidden');
    } else {
        previewEl.innerHTML = `<span>${escapeHtml(fallbackInitials)}</span>`;
        removeBtn.classList.add('hidden');
    }
}

function clearPortalPhoto(prefix) {
    const fileEl = document.getElementById(`${prefix}PhotoFile`);
    if (fileEl) fileEl.value = '';
    setPortalPhotoPreview(prefix, '', prefix === 'tp' ? 'AN' : 'ÜY');
}

function setPhotoPreview(target, dataUrl) {
    const prefix = target === 'member' ? 'm' : 't';
    const hiddenInput = document.getElementById(`${prefix}PhotoData`);
    const previewEl = document.getElementById(`${prefix}PhotoPreview`);
    const removeBtn = document.getElementById(`${prefix}PhotoRemoveBtn`);

    hiddenInput.value = dataUrl || '';
    if (dataUrl) {
        previewEl.innerHTML = `<img src="${dataUrl}" alt="Profil Fotoğrafı">`;
        removeBtn.classList.remove('hidden');
    } else {
        removeBtn.classList.add('hidden');
        updatePhotoInitials(target);
    }
}

function clearPhoto(target) {
    const prefix = target === 'member' ? 'm' : 't';
    const fileInput = document.getElementById(`${prefix}PhotoFile`);
    if (fileInput) fileInput.value = '';
    setPhotoPreview(target, '');
}

function updatePhotoInitials(target) {
    const prefix = target === 'member' ? 'm' : 't';
    const dataUrl = document.getElementById(`${prefix}PhotoData`).value;
    if (dataUrl) return;

    const first = document.getElementById(`${prefix}FirstName`)?.value?.trim() || '';
    const last = document.getElementById(`${prefix}LastName`)?.value?.trim() || '';
    const initials = getInitials(first, last) || (target === 'member' ? 'ÜY' : 'AN');
    document.getElementById(`${prefix}PhotoPreview`).innerHTML = `<span>${escapeHtml(initials)}</span>`;
}

function renderAvatarHtml(person, extraClass = '') {
    const isFemale = person.gender === 'KADIN';
    const cls = `avatar ${isFemale ? 'female' : 'male'} ${extraClass}`.trim();
    if (person.photoData) {
        return `<div class="${cls}"><img src="${person.photoData}" alt="${escapeAttr(person.fullName || '')}"></div>`;
    }
    return `<div class="${cls}">${escapeHtml(getInitials(person.firstName, person.lastName))}</div>`;
}

// ==================== PRICING & CAMPAIGNS ====================

function renderPricingStrip() {
    const container = document.getElementById('pricingStrip');
    if (!container) return;

    const campaigns = (state.pricing.campaigns || []).filter(c => c.code !== 'STANDARD');
    if (campaigns.length === 0) {
        container.innerHTML = '';
        return;
    }

    container.innerHTML = campaigns.map(c => `
        <button type="button" class="campaign-pill-card" onclick="openMemberModalWithCampaign('${escapeAttr(c.code)}')">
            <div class="campaign-pill-top">
                <strong>${escapeHtml(c.name)}</strong>
                <span class="badge badge-orange">${escapeHtml(c.badge)}</span>
            </div>
            <p>${escapeHtml(c.description)}</p>
        </button>
    `).join('');
}

function openMemberModalWithCampaign(campaignCode) {
    openMemberModal();
    const select = document.getElementById('mCampaignCode');
    if (select) {
        select.value = campaignCode;
        handleCampaignChange();
    }
}

function calculateLocalPricing(requestedMonths, campaignCode) {
    const basePrices = state.pricing.basePrices || { 1: 1500, 3: 4000, 6: 7200, 12: 12600 };
    let paidMonths = [1, 3, 6, 12].includes(requestedMonths) ? requestedMonths : 3;
    let bonusMonths = 0;
    let discountPercent = 0;
    let label = 'Standart tarife';

    switch (campaignCode) {
        case 'CAMP_3_PLUS_1': paidMonths = 3; bonusMonths = 1; label = '3+1 Kampanyası (+1 ay hediye)'; break;
        case 'CAMP_6_PLUS_2': paidMonths = 6; bonusMonths = 2; label = '6+2 Kampanyası (+2 ay hediye)'; break;
        case 'STUDENT': discountPercent = 25; label = 'Öğrenci %25 indirim'; break;
        case 'STUDENT_3_PLUS_1': paidMonths = 3; bonusMonths = 1; discountPercent = 25; label = 'Öğrenci %25 + 1 ay hediye'; break;
        case 'EARLY_BIRD': discountPercent = 15; label = 'Gündüz paketi %15 indirim'; break;
        default: break;
    }

    const basePrice = Number(basePrices[paidMonths] ?? basePrices[String(paidMonths)] ?? 1500);
    const discountAmount = Math.round((basePrice * discountPercent) / 100);
    const finalPrice = Math.max(0, basePrice - discountAmount);

    return { paidMonths, bonusMonths, totalMonths: paidMonths + bonusMonths, basePrice, discountAmount, finalPrice, label };
}

function handleCampaignChange() {
    const code = document.getElementById('mCampaignCode').value;
    const monthsEl = document.getElementById('mMembershipMonths');
    if (code === 'CAMP_3_PLUS_1' || code === 'STUDENT_3_PLUS_1') {
        monthsEl.value = '3';
    } else if (code === 'CAMP_6_PLUS_2') {
        monthsEl.value = '6';
    }
    updateMemberPreview();
}

function handleDurationChange() {
    const months = parseInt(document.getElementById('mMembershipMonths').value, 10);
    const campEl = document.getElementById('mCampaignCode');
    if ((campEl.value === 'CAMP_3_PLUS_1' || campEl.value === 'STUDENT_3_PLUS_1') && months !== 3) {
        campEl.value = 'STANDARD';
    } else if (campEl.value === 'CAMP_6_PLUS_2' && months !== 6) {
        campEl.value = 'STANDARD';
    }
    updateMemberPreview();
}

// ==================== EXPERIENCE BADGE HELPER ====================

function getExperienceBadgeInfo(years) {
    const y = Math.max(0, parseInt(years, 10) || 0);
    if (y >= 10) return { cls: 'exp-master', icon: '💎', label: 'Master Uzman', text: `💎 Master Uzman (${y} Yıl)` };
    if (y >= 5) return { cls: 'exp-senior', icon: '⭐', label: 'Kıdemli Antrenör', text: `⭐ Kıdemli Antrenör (${y} Yıl)` };
    if (y >= 2) return { cls: 'exp-experienced', icon: '🏅', label: 'Deneyimli', text: `🏅 Deneyimli (${y} Yıl)` };
    return { cls: 'exp-rookie', icon: '🌱', label: 'Yeni Nesil', text: `🌱 Yeni Nesil (${y} Yıl)` };
}

function updateTrainerExperiencePreview() {
    const years = document.getElementById('tExperienceYears').value;
    const info = getExperienceBadgeInfo(years);
    document.getElementById('tExperienceBadgePreview').innerHTML =
        `<span class="badge ${info.cls}">${escapeHtml(info.text)}</span>`;
}

// ==================== ADMIN DASHBOARD RENDERING ====================

function renderDashboard(stats) {
    if (!stats) return;

    document.getElementById('kpiTotalMembers').textContent = stats.totalMembers;
    document.getElementById('kpiCampaignHint').textContent = `${stats.campaignMemberCount || 0} kampanyalı üyelik`;
    document.getElementById('kpiFemaleMembers').textContent = stats.femaleMembers;
    document.getElementById('kpiFemalePct').textContent = `%${stats.femalePercentage} oran`;
    document.getElementById('kpiMaleMembers').textContent = stats.maleMembers;
    document.getElementById('kpiMalePct').textContent = `%${stats.malePercentage} oran`;
    document.getElementById('kpiTotalTrainers').textContent = stats.totalTrainers;
    document.getElementById('kpiTrainerBreakdown').textContent = `${stats.femaleTrainers} Kadın / ${stats.maleTrainers} Erkek`;
    document.getElementById('kpiExpiringSoon').textContent = stats.expiringSoonCount;
    document.getElementById('kpiExpiredHint').textContent = stats.expiredCount > 0
        ? `14 gün içinde • ${stats.expiredCount} süresi dolmuş`
        : '14 gün içinde biten';
    document.getElementById('kpiTotalRevenue').textContent = formatCurrency(stats.totalRevenue || 0);

    const fPct = stats.totalMembers > 0 ? stats.femalePercentage : 50;
    const mPct = stats.totalMembers > 0 ? stats.malePercentage : 50;
    document.getElementById('barFemale').style.width = `${fPct}%`;
    document.getElementById('barMale').style.width = `${mPct}%`;
    document.getElementById('legendFemaleCount').textContent = `${stats.femaleMembers} Kadın Üye`;
    document.getElementById('legendFemalePct').textContent = `%${stats.femalePercentage}`;
    document.getElementById('legendMaleCount').textContent = `${stats.maleMembers} Erkek Üye`;
    document.getElementById('legendMalePct').textContent = `%${stats.malePercentage}`;

    const bmiMap = stats.bmiDistribution || {};
    const total = Math.max(1, stats.totalMembers);
    const bmiItems = [
        { key: 'UNDERWEIGHT', label: 'Zayıf (<18.5)', cls: 'fill-underweight' },
        { key: 'NORMAL', label: 'Normal', cls: 'fill-normal' },
        { key: 'OVERWEIGHT', label: 'Fazla Kilolu', cls: 'fill-overweight' },
        { key: 'OBESE', label: 'Obezite (≥30)', cls: 'fill-obese' }
    ];
    document.getElementById('bmiDistributionBars').innerHTML = bmiItems.map(item => {
        const count = bmiMap[item.key] || 0;
        const pct = stats.totalMembers > 0 ? Math.round((count / total) * 100) : 0;
        return `
            <div class="bmi-bar-row">
                <span>${item.label}</span>
                <div class="progress-track">
                    <div class="progress-fill ${item.cls}" style="width:${pct}%"></div>
                </div>
                <strong class="text-right">${count} üye</strong>
            </div>
        `;
    }).join('');

    const trainersContainer = document.getElementById('dashboardTrainerBars');
    const trainers = stats.trainers || [];
    if (trainers.length === 0) {
        trainersContainer.innerHTML = `<p class="cell-sub">Henüz kayıtlı antrenör bulunmuyor.</p>`;
    } else {
        trainersContainer.innerHTML = trainers.map(t => {
            const pct = Math.min(100, t.occupancyRate || 0);
            const fillCls = pct >= 95 ? 'fill-high' : pct >= 70 ? 'fill-mid' : 'fill-low';
            const expInfo = getExperienceBadgeInfo(t.experienceYears);
            return `
                <div class="occ-item">
                    <div class="occ-top">
                        <div class="occ-name">
                            ${renderAvatarHtml(t)}
                            <div>
                                <div>${escapeHtml(t.fullName)}</div>
                                <span class="badge ${expInfo.cls}" style="margin-top:3px;font-size:0.68rem;">${escapeHtml(expInfo.text)}</span>
                            </div>
                        </div>
                        <span class="occ-meta"><strong>${t.currentMemberCount}</strong> / ${t.maxCapacity} (%${pct})</span>
                    </div>
                    <div class="progress-track">
                        <div class="progress-fill ${fillCls}" style="width:${pct}%"></div>
                    </div>
                </div>
            `;
        }).join('');
    }

    const expContainer = document.getElementById('expiringMembersList');
    const expiring = stats.expiringMembers || [];
    if (expiring.length === 0) {
        expContainer.innerHTML = `<p class="cell-sub">Yakın tarihte bitecek veya süresi dolmuş üyelik bulunmuyor.</p>`;
    } else {
        expContainer.innerHTML = expiring.map(m => {
            const badge = m.remainingDays < 0
                ? `<span class="badge badge-danger">${Math.abs(m.remainingDays)} gün geçti</span>`
                : `<span class="badge badge-warning">${m.remainingDays} gün kaldı</span>`;
            return `
                <div class="expiring-card">
                    <div class="member-cell">
                        ${renderAvatarHtml(m)}
                        <div>
                            <strong>${escapeHtml(m.fullName)}</strong>
                            <span>Bitiş: ${formatDate(m.expirationDate)} • ${escapeHtml(m.phone)}</span>
                        </div>
                    </div>
                    ${badge}
                </div>
            `;
        }).join('');
    }
}

// ==================== ADMIN MEMBERS VIEW & CRUD ====================

function setMemberGenderFilter(gender) {
    state.memberGenderFilter = gender;
    document.querySelectorAll('#memberGenderTabs .filter-tab').forEach(btn => {
        btn.classList.toggle('active', btn.dataset.gender === gender);
    });
    renderMembersTable();
}

function setMemberPaymentFilter(paymentMethod) {
    state.memberPaymentFilter = paymentMethod;
    document.querySelectorAll('#memberPaymentTabs .filter-tab').forEach(btn => {
        btn.classList.toggle('active', btn.dataset.payment === paymentMethod);
    });
    renderMembersTable();
}

function handleMemberSearch() {
    state.memberSearch = document.getElementById('memberSearchInput').value.trim().toLowerCase();
    renderMembersTable();
}

function renderMembersTable() {
    const allCount = state.members.length;
    const femaleCount = state.members.filter(m => m.gender === 'KADIN').length;
    const maleCount = state.members.filter(m => m.gender === 'ERKEK').length;

    document.getElementById('tabCountAll').textContent = allCount;
    document.getElementById('tabCountFemale').textContent = femaleCount;
    document.getElementById('tabCountMale').textContent = maleCount;

    const filtered = state.members.filter(m => {
        if (state.memberGenderFilter !== 'ALL' && m.gender !== state.memberGenderFilter) return false;
        const memberPay = (m.lastPaymentMethod || 'CASH').toUpperCase();
        if (state.memberPaymentFilter !== 'ALL' && memberPay !== state.memberPaymentFilter) return false;
        if (state.memberSearch) {
            const hay = `${m.fullName} ${m.phone} ${m.trainerName || ''} ${m.campaignName || ''}`.toLowerCase();
            if (!hay.includes(state.memberSearch)) return false;
        }
        return true;
    });

    const tbody = document.getElementById('membersTableBody');
    const emptyState = document.getElementById('membersEmptyState');

    if (filtered.length === 0) {
        tbody.innerHTML = '';
        emptyState.classList.remove('hidden');
        return;
    }

    emptyState.classList.add('hidden');
    tbody.innerHTML = filtered.map(m => {
        const isFemale = m.gender === 'KADIN';
        const bmiBadgeClass = getBmiBadgeClass(m.bmiCategory);
        const remainingBadge = getRemainingDaysBadge(m.remainingDays, m.membershipStatus);
        const paymentBadge = renderPaymentMethodBadge(m.lastPaymentMethod);
        const durationLabel = m.bonusMonths > 0
            ? `${m.membershipMonths}+${m.bonusMonths} Ay (${m.totalMonths} Ay)`
            : `${m.membershipMonths} Ay`;
        const campaignTag = (m.campaignCode && m.campaignCode !== 'STANDARD')
            ? `<span class="badge badge-purple" style="margin-top:4px;font-size:0.7rem;">${escapeHtml(m.campaignName)}</span>`
            : `<span class="cell-sub">Standart</span>`;
        const priceHtml = m.finalPrice > 0
            ? `<strong style="color:#86efac;">${formatCurrency(m.finalPrice)}</strong>`
            : `<span class="cell-sub">-</span>`;
        const progressPct = Math.min(100, Math.max(0, m.membershipProgressPercent || 0));
        const progFillCls = m.remainingDays < 0 ? 'fill-high' : m.remainingDays <= 14 ? 'fill-mid' : 'fill-low';
        const trainerHtml = m.trainerName
            ? `<span class="cell-title">${escapeHtml(m.trainerName)}</span>
               <span class="cell-sub">${m.trainerGender === 'KADIN' ? 'Kadın Antrenör' : 'Erkek Antrenör'}</span>`
            : `<span class="badge badge-warning">Atanmamış</span>`;

        return `
            <tr>
                <td>
                    <div class="member-cell">
                        ${renderAvatarHtml(m)}
                        <div>
                            <span class="cell-title">${escapeHtml(m.fullName)}</span>
                            <span class="cell-sub">${m.age ?? '-'} yaş • ${escapeHtml(m.phone)}</span>
                        </div>
                    </div>
                </td>
                <td><span class="badge ${isFemale ? 'badge-female' : 'badge-male'}">${isFemale ? 'Kadın' : 'Erkek'}</span></td>
                <td>
                    <span class="cell-title">${m.heightCm} cm / ${m.weightKg} kg</span>
                    <div style="margin-top:4px;">
                        <span class="badge ${bmiBadgeClass}">VKİ ${Number(m.bmi).toFixed(1)} • ${escapeHtml(m.bmiCategoryLabel)}</span>
                    </div>
                </td>
                <td>
                    <div style="display:flex;align-items:center;gap:8px;flex-wrap:wrap;">
                        <span class="cell-title">${durationLabel}</span>
                        ${priceHtml}
                    </div>
                    <div>${campaignTag}</div>
                </td>
                <td>${paymentBadge}</td>
                <td>
                    <div>${remainingBadge}</div>
                    <div class="member-progress-wrap">
                        <div class="progress-track" style="height:6px;">
                            <div class="progress-fill ${progFillCls}" style="width:${progressPct}%"></div>
                        </div>
                        <div class="member-progress-meta">
                            <span>${formatDate(m.registrationDate)}</span>
                            <span>${formatDate(m.expirationDate)}</span>
                        </div>
                    </div>
                </td>
                <td>${trainerHtml}</td>
                <td class="text-right">
                    <div class="action-group">
                        <button class="btn btn-secondary btn-xs" onclick="openMemberProgramModal(${m.id}, false)">Programı Gör</button>
                        <button class="btn-icon" title="Düzenle" onclick="openMemberModal(${m.id})">
                            <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" width="15" height="15">
                                <path d="M11 4H4a2 2 0 0 0-2 2v14a2 2 0 0 0 2 2h14a2 2 0 0 0 2-2v-7"/>
                                <path d="M18.5 2.5a2.121 2.121 0 0 1 3 3L12 15l-4 1 1-4 9.5-9.5z"/>
                            </svg>
                        </button>
                        <button class="btn-icon danger" title="Sil" onclick="confirmDelete('member', ${m.id}, '${escapeAttr(m.fullName)}')">
                            <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" width="15" height="15">
                                <polyline points="3 6 5 6 21 6"/>
                                <path d="M19 6l-1 14a2 2 0 0 1-2 2H8a2 2 0 0 1-2-2L5 6"/>
                                <path d="M10 11v6M14 11v6"/>
                            </svg>
                        </button>
                    </div>
                </td>
            </tr>
        `;
    }).join('');
}

// ==================== ADMIN PAYMENTS / CASH DESK VIEW ====================

function setPaymentsMethodFilter(method) {
    state.paymentsMethodFilter = method;
    document.querySelectorAll('#paymentsMethodTabs .filter-tab').forEach(btn => {
        btn.classList.toggle('active', btn.dataset.method === method);
    });
    renderPaymentsTable();
}

function renderPaymentsView() {
    const d = state.paymentsData || {};
    const list = d.payments || [];

    const totalEl = document.getElementById('payKpiTotal');
    if (totalEl) totalEl.textContent = formatCurrency(d.totalRevenue || 0);
    const totalHint = document.getElementById('payKpiTotalHint');
    if (totalHint) totalHint.textContent = `${d.totalCount ?? list.length} ödeme işlemi`;

    const cashEl = document.getElementById('payKpiCash');
    if (cashEl) cashEl.textContent = formatCurrency(d.cashTotal || 0);
    const cashHint = document.getElementById('payKpiCashHint');
    if (cashHint) cashHint.textContent = `${d.cashCount ?? 0} nakit işlem`;

    const cardEl = document.getElementById('payKpiCard');
    if (cardEl) cardEl.textContent = formatCurrency(d.cardTotal || 0);
    const cardHint = document.getElementById('payKpiCardHint');
    if (cardHint) cardHint.textContent = `${d.cardCount ?? 0} kartlı tahsilat`;

    const allTab = document.getElementById('payTabAllCount');
    if (allTab) allTab.textContent = list.length;
    const cashTab = document.getElementById('payTabCashCount');
    if (cashTab) cashTab.textContent = list.filter(p => (p.paymentMethod || 'CASH').toUpperCase() === 'CASH').length;
    const cardTab = document.getElementById('payTabCardCount');
    if (cardTab) cardTab.textContent = list.filter(p => (p.paymentMethod || '').toUpperCase() === 'CARD').length;

    renderPaymentsTable();
}

function renderPaymentsTable() {
    const list = state.paymentsData?.payments || [];
    const search = (document.getElementById('paymentsSearchInput')?.value || '').trim().toLowerCase();

    const filtered = list.filter(p => {
        const method = (p.paymentMethod || 'CASH').toUpperCase();
        if (state.paymentsMethodFilter !== 'ALL' && method !== state.paymentsMethodFilter) return false;
        if (search) {
            const hay = `${p.memberName || ''} ${p.packageName || ''} ${p.transactionTypeLabel || ''}`.toLowerCase();
            if (!hay.includes(search)) return false;
        }
        return true;
    });

    const tbody = document.getElementById('paymentsTableBody');
    const emptyEl = document.getElementById('paymentsEmptyState');
    if (!tbody || !emptyEl) return;

    if (filtered.length === 0) {
        tbody.innerHTML = '';
        emptyEl.classList.remove('hidden');
        return;
    }

    emptyEl.classList.add('hidden');
    tbody.innerHTML = filtered.map(p => {
        const txBadge = renderTransactionTypeBadge(p.transactionType);
        const payBadge = renderPaymentMethodBadge(p.paymentMethod, p.cardLast4);
        const deleteLabel = `${p.memberName || 'Üye'} (${formatCurrency(p.amount)})`;
        return `
            <tr>
                <td>
                    <span class="cell-title">${escapeHtml(p.memberName || '-')}</span>
                    ${p.memberId ? `<span class="cell-sub">Üye #${p.memberId}</span>` : ''}
                </td>
                <td>
                    <span class="cell-title">${escapeHtml(p.packageName || '-')}</span>
                </td>
                <td>${txBadge}</td>
                <td><strong style="color:#86efac;font-size:0.94rem;">${formatCurrency(p.amount)}</strong></td>
                <td>${payBadge}</td>
                <td><span class="cell-sub" style="color:var(--text-primary);">${formatDateTime(p.createdAt)}</span></td>
                <td class="text-right">
                    <div class="action-group">
                        <button class="btn-icon danger" title="Ödeme Kaydını Sil" onclick="confirmDelete('payment', ${p.id}, '${escapeAttr(deleteLabel)}')">
                            <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" width="15" height="15">
                                <polyline points="3 6 5 6 21 6"/>
                                <path d="M19 6l-1 14a2 2 0 0 1-2 2H8a2 2 0 0 1-2-2L5 6"/>
                                <path d="M10 11v6M14 11v6"/>
                            </svg>
                        </button>
                    </div>
                </td>
            </tr>
        `;
    }).join('');
}

// ==================== ADMIN LOGIN LOGS VIEW ====================

function setLoginLogsRoleFilter(role) {
    state.loginLogsRoleFilter = role;
    document.querySelectorAll('#loginLogsRoleTabs .filter-tab').forEach(btn => {
        btn.classList.toggle('active', btn.dataset.role === role);
    });
    renderLoginLogsTable();
}

function renderLoginLogsView() {
    const logs = state.loginLogs || [];
    const allCount = logs.length;
    const memberCount = logs.filter(l => (l.role || '').toUpperCase() === 'MEMBER').length;
    const trainerCount = logs.filter(l => (l.role || '').toUpperCase() === 'TRAINER').length;

    const allEl = document.getElementById('logTabAllCount');
    if (allEl) allEl.textContent = allCount;
    const memEl = document.getElementById('logTabMemberCount');
    if (memEl) memEl.textContent = memberCount;
    const trEl = document.getElementById('logTabTrainerCount');
    if (trEl) trEl.textContent = trainerCount;

    renderLoginLogsTable();
}

function renderLoginLogsTable() {
    const logs = state.loginLogs || [];
    const search = (document.getElementById('loginLogsSearchInput')?.value || '').trim().toLowerCase();

    const filtered = logs.filter(l => {
        const role = (l.role || '').toUpperCase();
        if (state.loginLogsRoleFilter !== 'ALL' && role !== state.loginLogsRoleFilter) return false;
        if (search && !(l.fullName || '').toLowerCase().includes(search)) return false;
        return true;
    });

    const tbody = document.getElementById('loginLogsTableBody');
    const emptyEl = document.getElementById('loginLogsEmptyState');
    if (!tbody || !emptyEl) return;

    if (filtered.length === 0) {
        tbody.innerHTML = '';
        emptyEl.classList.remove('hidden');
        return;
    }

    emptyEl.classList.add('hidden');
    tbody.innerHTML = filtered.map(l => {
        const isTrainer = (l.role || '').toUpperCase() === 'TRAINER';
        const roleBadge = isTrainer
            ? `<span class="badge badge-orange">🏅 Antrenör</span>`
            : `<span class="badge badge-info">🏋️ Üye</span>`;
        return `
            <tr>
                <td><span class="cell-sub">#${l.id}</span></td>
                <td>
                    <span class="cell-title">${escapeHtml(l.fullName || '-')}</span>
                    <span class="cell-sub">Kullanıcı ID: ${l.userId}</span>
                </td>
                <td>${roleBadge}</td>
                <td><span class="cell-sub" style="color:var(--text-primary);">${formatDateTime(l.loginTime)}</span></td>
            </tr>
        `;
    }).join('');
}

function openSelfRegisterModal() {
    if (!state.dbConnected) {
        showToast('MySQL Bağlı Değil', 'Kayıt olmak için önce MySQL bağlantısı kurulmalıdır.', 'warning');
        openDbModal();
        return;
    }
    openMemberModal(null, true);
}

function openMemberModal(memberId = null, selfRegister = false) {
    if (!state.dbConnected) {
        showToast('MySQL Bağlı Değil', 'Üye işlemi yapmadan önce veritabanı bağlantısını kurun.', 'warning');
        openDbModal();
        return;
    }

    const form = document.getElementById('memberForm');
    form.reset();
    document.getElementById('memberId').value = '';
    document.getElementById('mSelfRegisterMode').value = selfRegister ? 'true' : 'false';
    clearPhoto('member');

    const isEdit = !selfRegister && memberId !== null;
    document.getElementById('memberModalTitle').textContent = selfRegister
        ? 'Yeni Üye Kaydı Oluştur'
        : (isEdit ? 'Üye Bilgilerini Düzenle' : 'Yeni Üye Ekle');
    document.getElementById('memberModalSubtitle').textContent = selfRegister
        ? 'Kayıt olduğunuzda antrenörünüz ve VKİ programınız otomatik atanır, anında giriş yaparsınız.'
        : 'Profil fotoğrafı, kampanya/ücret, VKİ programı ve otomatik antrenör ataması tek ekranda.';
    document.getElementById('memberSubmitBtn').textContent = selfRegister
        ? 'Ödemeye Geç & Kayıt Ol'
        : (isEdit ? 'Değişiklikleri Kaydet' : 'Üyeyi Kaydet');

    const payMethodGroup = document.getElementById('paymentMethodGroup');
    const payHintWrap = document.getElementById('memberPaymentHintWrap');
    if (payMethodGroup) {
        payMethodGroup.classList.toggle('hidden', selfRegister);
    }
    if (payHintWrap) {
        payHintWrap.classList.toggle('hidden', selfRegister || isEdit);
    }

    const passLabel = document.getElementById('mPasswordLabel');
    const passInput = document.getElementById('mPassword');
    if (selfRegister) {
        passLabel.textContent = 'Giriş Şifrenizi Belirleyin *';
        passInput.placeholder = 'En az 4 karakter';
    } else if (isEdit) {
        passLabel.textContent = 'Yeni Şifre (Opsiyonel — Değiştirmek isterseniz)';
        passInput.placeholder = 'Boş bırakılırsa mevcut şifre korunur';
    } else {
        passLabel.textContent = 'Üye Portal Şifresi (Opsiyonel — Varsayılan: 123456)';
        passInput.placeholder = 'Boş bırakılırsa 123456 atanır';
    }

    const prefGroup = document.getElementById('trainerPrefGroup');
    const manualGroup = document.getElementById('manualTrainerGroup');

    if (isEdit) {
        const m = state.members.find(x => x.id === memberId);
        if (!m) return;

        document.getElementById('memberId').value = m.id;
        document.getElementById('mFirstName').value = m.firstName;
        document.getElementById('mLastName').value = m.lastName;
        document.getElementById('mGender').value = m.gender;
        document.getElementById('mBirthDate').value = m.birthDate;
        document.getElementById('mPhone').value = m.phone;
        document.getElementById('mHeightCm').value = m.heightCm;
        document.getElementById('mWeightKg').value = m.weightKg;
        document.getElementById('mMembershipMonths').value = String(m.membershipMonths);
        document.getElementById('mCampaignCode').value = m.campaignCode || 'STANDARD';
        document.getElementById('mRegistrationDate').value = m.registrationDate;
        document.getElementById('mTrainerPreference').value = m.trainerPreference || 'SAME_GENDER';
        const pmEl = document.getElementById('mPaymentMethod');
        if (pmEl) pmEl.value = (m.lastPaymentMethod || 'CASH').toUpperCase();
        setPhotoPreview('member', m.photoData || '');

        const select = document.getElementById('mTrainerId');
        const options = ['<option value="">-- Antrenör Atanmamış --</option>'];
        state.trainers.forEach(t => {
            const isCurrent = m.trainerId === t.id;
            const fullText = (!t.available && !isCurrent) ? ' [DOLU]' : '';
            const gTag = t.gender === 'KADIN' ? 'Kadın' : 'Erkek';
            const expInfo = getExperienceBadgeInfo(t.experienceYears);
            options.push(
                `<option value="${t.id}" ${isCurrent ? 'selected' : ''} ${(!t.available && !isCurrent) ? 'disabled' : ''}>
                    ${escapeHtml(t.fullName)} (${gTag} • ${expInfo.label} ${t.experienceYears}y • ${t.currentMemberCount}/${t.maxCapacity})${fullText}
                </option>`
            );
        });
        select.innerHTML = options.join('');
        document.getElementById('mAutoReassign').checked = false;
        select.disabled = false;

        prefGroup.classList.remove('hidden');
        manualGroup.classList.remove('hidden');
    } else {
        document.getElementById('mRegistrationDate').value = getTodayIso();
        document.getElementById('mMembershipMonths').value = '3';
        document.getElementById('mCampaignCode').value = 'STANDARD';
        document.getElementById('mTrainerPreference').value = 'SAME_GENDER';
        const pmEl = document.getElementById('mPaymentMethod');
        if (pmEl) pmEl.value = 'CASH';
        prefGroup.classList.remove('hidden');
        manualGroup.classList.add('hidden');
    }

    handleMemberPaymentMethodChange();
    updateMemberPreview();
    openModal('memberModal');

    const body = document.querySelector('#memberModal .modal-body');
    if (body) body.scrollTop = 0;
}

function handleMemberPaymentMethodChange() {
    const selfRegister = document.getElementById('mSelfRegisterMode')?.value === 'true';
    const isEdit = !selfRegister && Boolean(document.getElementById('memberId')?.value);
    const pmEl = document.getElementById('mPaymentMethod');
    const hintBox = document.getElementById('memberPaymentHintBox');
    const submitBtn = document.getElementById('memberSubmitBtn');
    if (!pmEl || selfRegister || isEdit) return;

    const method = pmEl.value || 'CASH';
    if (method === 'CARD') {
        if (hintBox) {
            hintBox.className = 'member-payment-hint card-hint';
            hintBox.textContent = '💳 Kredi kartı seçildi.';
        }
    } else {
        if (hintBox) {
            hintBox.className = 'member-payment-hint cash-hint';
            hintBox.textContent = '💵 Nakit ödeme seçildi.';
        }
    }
    if (submitBtn) submitBtn.textContent = 'Üyeyi Kaydet';
}

function toggleManualTrainerSelect() {
    const autoCheck = document.getElementById('mAutoReassign').checked;
    document.getElementById('mTrainerId').disabled = autoCheck;
}

function updateMemberPreview() {
    const height = parseFloat(document.getElementById('mHeightCm').value);
    const weight = parseFloat(document.getElementById('mWeightKg').value);
    const regDateStr = document.getElementById('mRegistrationDate').value;
    const months = parseInt(document.getElementById('mMembershipMonths').value, 10) || 1;
    const campaignCode = document.getElementById('mCampaignCode').value || 'STANDARD';

    const bmiValEl = document.getElementById('previewBmiValue');
    const bmiBadgeEl = document.getElementById('previewBmiBadge');
    const progNameEl = document.getElementById('previewProgramName');
    const durSummaryEl = document.getElementById('previewDurationSummary');
    const expDateEl = document.getElementById('previewExpDate');
    const basePriceEl = document.getElementById('previewBasePrice');
    const finalPriceEl = document.getElementById('previewFinalPrice');
    const discountNoteEl = document.getElementById('previewDiscountNote');

    if (height >= 100 && height <= 250 && weight >= 30 && weight <= 300) {
        const hm = height / 100;
        const bmi = Math.round((weight / (hm * hm)) * 10) / 10;
        bmiValEl.textContent = bmi.toFixed(1);

        let cat, label, progName;
        if (bmi < 18.5) { cat = 'UNDERWEIGHT'; label = 'Zayıf'; progName = 'Kilo Alma & Kas Kütlesi (Bulking) Programı'; }
        else if (bmi < 25) { cat = 'NORMAL'; label = 'Normal'; progName = 'Form Koruma & Atletik Fit Program'; }
        else if (bmi < 30) { cat = 'OVERWEIGHT'; label = 'Fazla Kilolu'; progName = 'Yağ Yakımı & Kondisyon Programı'; }
        else { cat = 'OBESE'; label = 'Obezite'; progName = 'Düşük Etkili Kardiyo & Başlangıç Destek Programı'; }

        bmiBadgeEl.className = `badge ${getBmiBadgeClass(cat)}`;
        bmiBadgeEl.textContent = label;
        progNameEl.textContent = progName;
    } else {
        bmiValEl.textContent = '--';
        bmiBadgeEl.className = 'badge badge-neutral';
        bmiBadgeEl.textContent = 'Boy & kilo girin';
        progNameEl.textContent = 'Otomatik belirlenecek';
    }

    const pricing = calculateLocalPricing(months, campaignCode);
    durSummaryEl.textContent = pricing.bonusMonths > 0
        ? `${pricing.paidMonths}+${pricing.bonusMonths} = ${pricing.totalMonths} Ay`
        : `${pricing.paidMonths} Ay`;

    if (regDateStr) {
        const d = new Date(regDateStr + 'T00:00:00');
        d.setMonth(d.getMonth() + pricing.totalMonths);
        expDateEl.textContent = `Bitiş: ${d.toLocaleDateString('tr-TR', { day: '2-digit', month: 'long', year: 'numeric' })}`;
    } else {
        expDateEl.textContent = 'Kayıt tarihi seçin';
    }

    if (pricing.discountAmount > 0) {
        basePriceEl.textContent = formatCurrency(pricing.basePrice);
        basePriceEl.classList.remove('hidden');
        discountNoteEl.textContent = `${pricing.label} (-${formatCurrency(pricing.discountAmount)})`;
    } else {
        basePriceEl.classList.add('hidden');
        discountNoteEl.textContent = pricing.label;
    }
    finalPriceEl.textContent = formatCurrency(pricing.finalPrice);
}

async function submitMemberForm(event) {
    event.preventDefault();

    const selfRegister = document.getElementById('mSelfRegisterMode').value === 'true';
    const id = document.getElementById('memberId').value;
    const isEdit = !selfRegister && Boolean(id);

    const payload = {
        firstName: document.getElementById('mFirstName').value.trim(),
        lastName: document.getElementById('mLastName').value.trim(),
        gender: document.getElementById('mGender').value,
        birthDate: document.getElementById('mBirthDate').value,
        phone: document.getElementById('mPhone').value.trim(),
        password: document.getElementById('mPassword').value,
        heightCm: parseFloat(document.getElementById('mHeightCm').value),
        weightKg: parseFloat(document.getElementById('mWeightKg').value),
        membershipMonths: parseInt(document.getElementById('mMembershipMonths').value, 10),
        campaignCode: document.getElementById('mCampaignCode').value,
        registrationDate: document.getElementById('mRegistrationDate').value,
        trainerPreference: document.getElementById('mTrainerPreference').value,
        photoData: document.getElementById('mPhotoData').value || ''
    };

    if (!payload.firstName || !payload.lastName) return showToast('Eksik Bilgi', 'Lütfen ad ve soyad alanlarını doldurun.', 'warning');
    if (!payload.birthDate) return showToast('Eksik Bilgi', 'Lütfen doğum tarihi seçin.', 'warning');
    if (!payload.phone) return showToast('Eksik Bilgi', 'Lütfen telefon numarası girin.', 'warning');
    if (selfRegister && (!payload.password || payload.password.length < 4)) {
        return showToast('Şifre Gerekli', 'Kayıt için en az 4 karakterli bir şifre belirleyin.', 'warning');
    }
    if (isNaN(payload.heightCm) || payload.heightCm < 100 || payload.heightCm > 250) {
        return showToast('Geçersiz Boy', 'Boy 100 cm ile 250 cm arasında olmalıdır.', 'warning');
    }
    if (isNaN(payload.weightKg) || payload.weightKg < 30 || payload.weightKg > 300) {
        return showToast('Geçersiz Kilo', 'Kilo 30 kg ile 300 kg arasında olmalıdır.', 'warning');
    }

    if (selfRegister) {
        const calc = calculateLocalPricing(payload.membershipMonths, payload.campaignCode);
        const campObj = (state.pricing.campaigns || []).find(c => c.code === payload.campaignCode);
        const campName = campObj ? campObj.name : 'Standart Üyelik';
        const durLabel = calc.bonusMonths > 0
            ? `${calc.paidMonths}+${calc.bonusMonths} Ay (${calc.totalMonths} Ay)`
            : `${calc.paidMonths} Ay`;

        openSimulatedPaymentModal({
            mode: 'SELF_REGISTER',
            initialMethod: 'CARD',
            membershipMonths: calc.paidMonths,
            campaignCode: payload.campaignCode,
            packageName: `${durLabel} — ${campName}`,
            packageMeta: `${calc.label} • Üyelik kaydı tamamlandığında hesabınız aktif olur`,
            amount: calc.finalPrice,
            actionType: 'NEW_REGISTRATION',
            selfRegisterPayload: payload
        });
        return;
    }

    const selectedPaymentMethod = document.getElementById('mPaymentMethod')?.value || 'CASH';
    payload.paymentMethod = selectedPaymentMethod;

    if (isEdit) {
        const autoReassign = document.getElementById('mAutoReassign').checked;
        payload.autoAssignTrainer = autoReassign;
        if (!autoReassign) {
            const tVal = document.getElementById('mTrainerId').value;
            payload.trainerId = tVal ? parseInt(tVal, 10) : null;
        }
    }

    try {
        const res = await apiRequest(isEdit ? `/api/members/${id}` : '/api/members', {
            method: isEdit ? 'PUT' : 'POST',
            body: JSON.stringify(payload)
        });
        closeModal('memberModal');
        showToast(isEdit ? 'Üye Güncellendi' : 'Üye Kaydedildi',
            res.assignmentMessage || 'İşlem başarıyla tamamlandı.',
            res.fallbackUsed ? 'warning' : 'success', 6000);
        await loadAdminData();
    } catch (err) {
        showToast('İşlem Hatası', err.message, 'error');
    }
}

// ==================== PERSONALIZED PROGRAM MODAL & SHARED BUILDER ====================

function buildPersonalizedProgramBodyHtml(detail) {
    const m = detail.member;
    const p = detail.program;

    let planDays = [];
    try {
        planDays = p?.weeklyPlanJson ? JSON.parse(p.weeklyPlanJson) : [];
    } catch {
        planDays = [];
    }

    const bmiCls = getBmiBadgeClass(m.bmiCategory);
    const daysHtml = renderWorkoutDaysHtml(planDays);

    return `
        <div class="personal-stats-grid">
            <div class="p-stat-card">
                <span>Ölçüm & VKİ (BMI)</span>
                <strong>${Number(m.bmi).toFixed(1)}</strong>
                <div style="margin-top:6px;">
                    <span class="badge ${bmiCls}">${escapeHtml(m.bmiCategoryLabel)}</span>
                </div>
            </div>
            <div class="p-stat-card">
                <span>Tahmini Günlük Kalori</span>
                <strong>${detail.estimatedDailyCalories} kcal</strong>
                <span style="margin-top:4px;">İdeal Kilo: ${detail.idealWeightMinKg} - ${detail.idealWeightMaxKg} kg</span>
            </div>
            <div class="p-stat-card">
                <span>Günlük Protein Hedefi</span>
                <strong>${detail.recommendedProteinGrams} gr</strong>
                <span style="margin-top:4px;">${m.heightCm} cm • ${m.weightKg} kg • ${m.age} yaş</span>
            </div>
            <div class="p-stat-card">
                <span>Günlük Su & Paket</span>
                <strong>${detail.recommendedWaterLiters} Litre</strong>
                <span style="margin-top:4px;">${escapeHtml(m.campaignName || 'Standart')} • ${m.remainingDays >= 0 ? `${m.remainingDays} gün kaldı` : 'Süresi doldu'}</span>
            </div>
        </div>

        ${m.trainerNote ? `
            <div class="trainer-note-highlight" style="margin-bottom:16px;">
                <h4>📝 Antrenörünüzün Özel Notu</h4>
                <p>${escapeHtml(m.trainerNote)}</p>
            </div>
        ` : ''}

        ${p ? `
            <div class="program-hero">
                <div>
                    <h3 style="font-size:1.05rem;">${escapeHtml(p.name)}</h3>
                    <p class="panel-desc">${escapeHtml(p.goal)}</p>
                    <div class="program-meta-pills">
                        ${p.custom ? `<span class="badge badge-purple">✨ Antrenör Özel Programı</span>` : ''}
                        <span class="badge badge-orange">Kod: ${escapeHtml(p.code)}</span>
                        <span class="badge badge-info">Haftada ${p.daysPerWeek} Gün</span>
                        <span class="badge badge-neutral">Seviye: ${escapeHtml(p.difficulty)}</span>
                    </div>
                </div>
            </div>

            ${daysHtml}

            <div class="nutrition-box">
                <h4>🥗 Temel Beslenme Önerisi</h4>
                <p>${escapeHtml(p.nutritionAdvice)}</p>
            </div>

            ${p.notes ? `
                <div class="notes-box">
                    <strong>💡 Uygulama Notu:</strong> ${escapeHtml(p.notes)}
                </div>
            ` : ''}
        ` : '<p class="cell-sub">Program detayı bulunamadı.</p>'}
    `;
}

async function openMemberProgramModal(memberId, isTrainerPortal = false) {
    try {
        const url = isTrainerPortal
            ? `/api/portal/trainer/members/${memberId}/program`
            : `/api/members/${memberId}/program`;
        const detail = await apiRequest(url);
        const m = detail.member;
        const p = detail.program;

        const avatarEl = document.getElementById('progModalAvatar');
        avatarEl.className = `avatar ${m.gender === 'KADIN' ? 'female' : 'male'}`;
        avatarEl.innerHTML = m.photoData
            ? `<img src="${m.photoData}" alt="${escapeAttr(m.fullName)}">`
            : escapeHtml(getInitials(m.firstName, m.lastName));

        document.getElementById('progModalTitle').textContent = `${m.fullName} — Kişiselleştirilmiş Program`;
        document.getElementById('progModalSubtitle').textContent = p
            ? `${p.name} (${p.bmiRange}) • Atanan Antrenör: ${m.trainerName || 'Atanmamış'}`
            : 'Bu üye için tanımlı program bulunamadı.';

        document.getElementById('progModalBody').innerHTML = buildPersonalizedProgramBodyHtml(detail);

        const editBtn = document.getElementById('progModalEditBtn');
        if (editBtn) {
            if (isTrainerPortal) {
                editBtn.classList.remove('hidden');
                editBtn.onclick = () => {
                    closeModal('programModal');
                    openTrainerProgramEditor({ mode: 'member', memberId: m.id });
                };
            } else {
                editBtn.classList.add('hidden');
                editBtn.onclick = null;
            }
        }

        openModal('programModal');
    } catch (err) {
        showToast('Program Yüklenemedi', err.message, 'error');
    }
}

// ==================== ADMIN TRAINERS VIEW & CRUD ====================

function setTrainerGenderFilter(gender) {
    state.trainerGenderFilter = gender;
    document.querySelectorAll('#trainerGenderTabs .filter-tab').forEach(btn => {
        btn.classList.toggle('active', btn.dataset.gender === gender);
    });
    renderTrainersGrid();
}

function renderTrainersGrid() {
    const grid = document.getElementById('trainersGrid');
    const filtered = state.trainers.filter(t =>
        state.trainerGenderFilter === 'ALL' || t.gender === state.trainerGenderFilter
    );

    if (filtered.length === 0) {
        grid.innerHTML = `
            <div class="panel empty-state" style="grid-column: 1 / -1;">
                <div class="empty-icon">🏅</div>
                <h4>Antrenör bulunamadı</h4>
                <p>Yeni antrenör ekleyerek otomatik atama kapasitesini artırabilirsiniz.</p>
                <button class="btn btn-primary" onclick="openTrainerModal()">+ Yeni Antrenör Ekle</button>
            </div>
        `;
        return;
    }

    grid.innerHTML = filtered.map(t => {
        const isFemale = t.gender === 'KADIN';
        const pct = Math.min(100, t.occupancyRate || 0);
        const fillCls = pct >= 95 ? 'fill-high' : pct >= 70 ? 'fill-mid' : 'fill-low';
        const expInfo = getExperienceBadgeInfo(t.experienceYears);
        const statusBadge = t.available
            ? `<span class="badge badge-success">Müsait (${t.remainingCapacity} boş)</span>`
            : `<span class="badge badge-danger">Kapasite Dolu</span>`;

        return `
            <div class="trainer-card">
                <div class="trainer-card-head">
                    <div class="trainer-identity">
                        ${renderAvatarHtml(t)}
                        <div>
                            <span class="cell-title">${escapeHtml(t.fullName)}</span>
                            <span class="cell-sub">${t.age ?? '-'} yaş • ${isFemale ? 'Kadın' : 'Erkek'}</span>
                        </div>
                    </div>
                    ${statusBadge}
                </div>

                <div class="trainer-details">
                    <div class="trainer-detail-row">
                        <span>Deneyim Rozeti</span>
                        <span class="badge ${expInfo.cls}">${escapeHtml(expInfo.text)}</span>
                    </div>
                    <div class="trainer-detail-row">
                        <span>Uzmanlık</span>
                        <span class="badge badge-orange">${escapeHtml(t.specialty)}</span>
                    </div>
                    <div class="trainer-detail-row">
                        <span>Telefon</span>
                        <strong style="color:var(--text-primary)">${escapeHtml(t.phone)}</strong>
                    </div>
                </div>

                <div class="trainer-capacity-box">
                    <div class="capacity-header">
                        <span>Üye Doluluk Oranı</span>
                        <strong>${t.currentMemberCount} / ${t.maxCapacity} (%${pct})</strong>
                    </div>
                    <div class="progress-track">
                        <div class="progress-fill ${fillCls}" style="width:${pct}%"></div>
                    </div>
                </div>

                <div class="trainer-card-actions">
                    <button class="btn btn-ghost btn-xs" onclick="openTrainerModal(${t.id})">Düzenle</button>
                    <button class="btn btn-ghost btn-xs" style="color:#fca5a5;" onclick="confirmDelete('trainer', ${t.id}, '${escapeAttr(t.fullName)}')">Sil</button>
                </div>
            </div>
        `;
    }).join('');
}

function openTrainerModal(trainerId = null) {
    if (!state.dbConnected) {
        showToast('MySQL Bağlı Değil', 'Antrenör eklemek için önce veritabanı bağlantısını kurun.', 'warning');
        openDbModal();
        return;
    }

    const form = document.getElementById('trainerForm');
    form.reset();
    document.getElementById('trainerId').value = '';
    clearPhoto('trainer');

    const isEdit = trainerId !== null;
    document.getElementById('trainerModalTitle').textContent = isEdit ? 'Antrenörü Düzenle' : 'Yeni Antrenör Ekle';
    document.getElementById('trainerSubmitBtn').textContent = isEdit ? 'Değişiklikleri Kaydet' : 'Antrenörü Kaydet';

    if (isEdit) {
        const t = state.trainers.find(x => x.id === trainerId);
        if (!t) return;
        document.getElementById('trainerId').value = t.id;
        document.getElementById('tFirstName').value = t.firstName;
        document.getElementById('tLastName').value = t.lastName;
        document.getElementById('tGender').value = t.gender;
        document.getElementById('tBirthDate').value = t.birthDate;
        document.getElementById('tPhone').value = t.phone;
        document.getElementById('tSpecialty').value = t.specialty;
        document.getElementById('tExperienceYears').value = t.experienceYears ?? 1;
        document.getElementById('tMaxCapacity').value = t.maxCapacity;
        setPhotoPreview('trainer', t.photoData || '');
    } else {
        document.getElementById('tMaxCapacity').value = 12;
        document.getElementById('tExperienceYears').value = 3;
    }

    updateTrainerExperiencePreview();
    openModal('trainerModal');

    const body = document.querySelector('#trainerModal .modal-body');
    if (body) body.scrollTop = 0;
}

async function submitTrainerForm(event) {
    event.preventDefault();
    const id = document.getElementById('trainerId').value;
    const isEdit = Boolean(id);

    const payload = {
        firstName: document.getElementById('tFirstName').value.trim(),
        lastName: document.getElementById('tLastName').value.trim(),
        gender: document.getElementById('tGender').value,
        birthDate: document.getElementById('tBirthDate').value,
        phone: document.getElementById('tPhone').value.trim(),
        password: document.getElementById('tPassword').value,
        specialty: document.getElementById('tSpecialty').value.trim(),
        experienceYears: parseInt(document.getElementById('tExperienceYears').value, 10),
        maxCapacity: parseInt(document.getElementById('tMaxCapacity').value, 10),
        photoData: document.getElementById('tPhotoData').value || ''
    };

    if (!payload.firstName || !payload.lastName || !payload.birthDate || !payload.phone || !payload.specialty) {
        return showToast('Eksik Bilgi', 'Lütfen tüm zorunlu alanları doldurun.', 'warning');
    }
    if (isNaN(payload.experienceYears) || payload.experienceYears < 0 || payload.experienceYears > 60) {
        return showToast('Geçersiz Deneyim', 'Deneyim süresi 0 ile 60 yıl arasında olmalıdır.', 'warning');
    }
    if (isNaN(payload.maxCapacity) || payload.maxCapacity < 1) {
        return showToast('Geçersiz Kapasite', 'Maksimum kapasite en az 1 olmalıdır.', 'warning');
    }

    try {
        await apiRequest(isEdit ? `/api/trainers/${id}` : '/api/trainers', {
            method: isEdit ? 'PUT' : 'POST',
            body: JSON.stringify(payload)
        });
        closeModal('trainerModal');
        showToast(isEdit ? 'Antrenör Güncellendi' : 'Antrenör Eklendi',
            `${payload.firstName} ${payload.lastName} başarıyla kaydedildi.`, 'success');
        await loadAdminData();
    } catch (err) {
        showToast('İşlem Hatası', err.message, 'error');
    }
}

// ==================== WORKOUT PROGRAMS VIEW ====================

function renderProgramsView() {
    const isTrainer = state.currentUser?.role === 'TRAINER';
    const trainerActionsEl = document.getElementById('programsTrainerActions');
    if (trainerActionsEl) {
        trainerActionsEl.classList.toggle('hidden', !isTrainer);
    }

    const customWrap = document.getElementById('trainerCustomProgramsWrap');
    if (customWrap) {
        if (isTrainer) {
            customWrap.classList.remove('hidden');
            renderTrainerCustomProgramsSection(customWrap);
        } else {
            customWrap.classList.add('hidden');
            customWrap.innerHTML = '';
        }
    }

    const tabsEl = document.getElementById('programTabs');
    const detailEl = document.getElementById('programDetailContainer');

    if (!state.programs || state.programs.length === 0) {
        tabsEl.innerHTML = '';
        detailEl.innerHTML = `<div class="panel empty-state"><h4>Henüz program şablonu yok</h4></div>`;
        return;
    }

    if (!state.selectedProgramId || !state.programs.some(p => p.id === state.selectedProgramId)) {
        state.selectedProgramId = state.programs[0].id;
    }

    tabsEl.innerHTML = state.programs.map(p => `
        <button class="program-tab-card ${p.id === state.selectedProgramId ? 'active' : ''}"
                onclick="selectProgramTemplate(${p.id})">
            <span class="pt-range">${escapeHtml(p.bmiRange)}</span>
            <h4>${escapeHtml(p.bmiCategoryLabel)}</h4>
            <p>${escapeHtml(p.name)}</p>
        </button>
    `).join('');

    const selected = state.programs.find(p => p.id === state.selectedProgramId);
    if (!selected) return;

    let planDays = [];
    try {
        planDays = selected.weeklyPlanJson ? JSON.parse(selected.weeklyPlanJson) : [];
    } catch {
        planDays = [];
    }

    detailEl.innerHTML = `
        <div class="panel">
            <div class="program-hero">
                <div>
                    <span class="badge ${getBmiBadgeClass(selected.bmiCategory)}" style="margin-bottom:8px;">
                        ${escapeHtml(selected.bmiCategoryLabel)} • ${escapeHtml(selected.bmiRange)}
                    </span>
                    <h2 style="font-size:1.25rem;">${escapeHtml(selected.name)}</h2>
                    <p class="panel-desc" style="margin-top:4px;">${escapeHtml(selected.goal)}</p>
                    <div class="program-meta-pills">
                        <span class="badge badge-orange">Program Kodu: ${escapeHtml(selected.code)}</span>
                        <span class="badge badge-info">Haftada ${selected.daysPerWeek} Gün</span>
                        <span class="badge badge-neutral">Seviye: ${escapeHtml(selected.difficulty)}</span>
                    </div>
                </div>
            </div>

            ${renderWorkoutDaysHtml(planDays)}

            <div class="nutrition-box">
                <h4>🥗 Temel Beslenme Planı</h4>
                <p>${escapeHtml(selected.nutritionAdvice)}</p>
            </div>

            ${selected.notes ? `
                <div class="notes-box">
                    <strong>💡 Uygulama Notu:</strong> ${escapeHtml(selected.notes)}
                </div>
            ` : ''}
        </div>
    `;
}

function selectProgramTemplate(programId) {
    state.selectedProgramId = programId;
    renderProgramsView();
}

function renderWorkoutDaysHtml(days) {
    if (!days || days.length === 0) {
        return '<p class="cell-sub">Haftalık hareket planı tanımlanmamış.</p>';
    }
    return `
        <div class="workout-days-grid">
            ${days.map(day => `
                <div class="day-card">
                    <div class="day-card-header">
                        <strong>${escapeHtml(day.day)}</strong>
                        <span>${escapeHtml(day.focus)}</span>
                    </div>
                    <table class="exercise-table">
                        <thead>
                            <tr>
                                <th>Hareket</th>
                                <th>Set</th>
                                <th>Tekrar</th>
                                <th>Dinlenme</th>
                            </tr>
                        </thead>
                        <tbody>
                            ${(day.exercises || []).map(ex => `
                                <tr>
                                    <td><strong>${escapeHtml(ex.name)}</strong></td>
                                    <td>${escapeHtml(ex.sets)}</td>
                                    <td>${escapeHtml(ex.reps)}</td>
                                    <td>${escapeHtml(ex.rest)}</td>
                                </tr>
                            `).join('')}
                        </tbody>
                    </table>
                </div>
            `).join('')}
        </div>
    `;
}

// ==================== DELETE CONFIRMATION ====================

function confirmDelete(type, id, label) {
    let title = 'Silme Onayı';
    let message = `"${label}" kaydını silmek istediğinize emin misiniz?`;
    let url = '';

    if (type === 'member') {
        title = 'Üye Silme Onayı';
        message = `"${label}" adlı üyeyi kalıcı olarak silmek istediğinize emin misiniz?`;
        url = `/api/members/${id}`;
    } else if (type === 'trainer') {
        title = 'Antrenör Silme Onayı';
        message = `"${label}" adlı antrenörü silmek istediğinize emin misiniz? Bu antrenöre bağlı üyelerin antrenör alanı boş olarak güncellenecektir.`;
        url = `/api/trainers/${id}`;
    } else if (type === 'payment') {
        title = 'Ödeme Kaydı Silme Onayı';
        message = `"${label}" ödeme kaydını kalıcı olarak silmek istediğinize emin misiniz? Bu işlem kasa toplamlarını da güncelleyecektir.`;
        url = `/api/payments/${id}`;
    } else if (type === 'trainer-program') {
        title = 'Program Şablonu Silme Onayı';
        message = `"${label}" özel program şablonunu kütüphanenizden silmek istediğinize emin misiniz? (Sporculara daha önce atanmış programlar etkilenmez.)`;
        url = `/api/portal/trainer/programs/${id}`;
    }

    document.getElementById('confirmTitle').textContent = title;
    document.getElementById('confirmMessage').textContent = message;

    const actionBtn = document.getElementById('confirmActionBtn');
    actionBtn.onclick = async () => {
        try {
            await apiRequest(url, { method: 'DELETE' });
            closeModal('confirmModal');
            showToast('Silindi', `${label} başarıyla silindi.`, 'success');
            if (type === 'trainer-program') {
                await loadTrainerPortalData();
            } else {
                await loadAdminData();
            }
        } catch (err) {
            showToast('Silme Hatası', err.message, 'error');
        }
    };

    openModal('confirmModal');
}

// ==================== MODAL & TOAST HELPERS ====================

function openModal(id) {
    document.getElementById(id).classList.add('open');
}

function closeModal(id) {
    document.getElementById(id).classList.remove('open');
}

document.addEventListener('click', e => {
    if (e.target.classList.contains('modal-overlay')) {
        if (e.target.id === 'paymentModal' && state.paymentProcessing) return;
        e.target.classList.remove('open');
    }
});

document.addEventListener('keydown', e => {
    if (e.key === 'Escape') {
        document.querySelectorAll('.modal-overlay.open').forEach(m => {
            if (m.id === 'paymentModal' && state.paymentProcessing) return;
            m.classList.remove('open');
        });
    }
});

function showToast(title, message, type = 'info', duration = 4500) {
    const container = document.getElementById('toastContainer');
    const toast = document.createElement('div');
    toast.className = `toast ${type}`;
    toast.innerHTML = `
        <div>
            <span class="toast-title">${escapeHtml(title)}</span>
            <span class="toast-msg">${escapeHtml(message)}</span>
        </div>
    `;
    container.appendChild(toast);
    setTimeout(() => {
        toast.style.opacity = '0';
        toast.style.transform = 'translateY(10px)';
        toast.style.transition = 'all 0.25s ease';
        setTimeout(() => toast.remove(), 260);
    }, duration);
}

// ==================== FORMATTING UTILITIES ====================

function getBmiBadgeClass(category) {
    switch (category) {
        case 'UNDERWEIGHT': return 'badge-info';
        case 'NORMAL': return 'badge-success';
        case 'OVERWEIGHT': return 'badge-warning';
        case 'OBESE': return 'badge-danger';
        default: return 'badge-neutral';
    }
}

function getRemainingDaysBadge(days, status) {
    if (status === 'UPCOMING') return `<span class="badge badge-info">Başlamadı (${days} gün)</span>`;
    if (days < 0) return `<span class="badge badge-danger">Süresi Doldu (${Math.abs(days)} gün önce)</span>`;
    if (days <= 14) return `<span class="badge badge-warning">${days} gün kaldı</span>`;
    return `<span class="badge badge-success">${days} gün kaldı</span>`;
}

function renderPaymentMethodBadge(method, cardLast4 = null) {
    if ((method || '').toUpperCase() === 'CARD') {
        const suffix = cardLast4 ? ` •••• ${escapeHtml(cardLast4)}` : '';
        return `<span class="badge badge-info">💳 Kredi Kartı${suffix}</span>`;
    }
    return `<span class="badge badge-success">💵 Nakit</span>`;
}

function renderTransactionTypeBadge(type) {
    switch ((type || '').toUpperCase()) {
        case 'UPGRADE':
            return `<span class="badge badge-success">↑ Yükseltme</span>`;
        case 'DOWNGRADE':
            return `<span class="badge badge-warning">↓ Düşürme</span>`;
        default:
            return `<span class="badge badge-purple">✨ Yeni Kayıt</span>`;
    }
}

function formatDateTime(isoStr) {
    if (!isoStr) return '-';
    const normalized = String(isoStr).replace(' ', 'T');
    const d = new Date(normalized);
    if (isNaN(d.getTime())) return String(isoStr);
    const datePart = d.toLocaleDateString('tr-TR', { day: '2-digit', month: '2-digit', year: 'numeric' });
    const timePart = d.toLocaleTimeString('tr-TR', { hour: '2-digit', minute: '2-digit' });
    return `${datePart} ${timePart}`;
}

function formatCurrency(amount) {
    const num = Number(amount) || 0;
    return '₺' + num.toLocaleString('tr-TR', { maximumFractionDigits: 0 });
}

function getInitials(first, last) {
    return `${(first || '').charAt(0)}${(last || '').charAt(0)}`.toUpperCase() || '?';
}

function formatDate(iso) {
    if (!iso) return '-';
    const d = new Date(iso + 'T00:00:00');
    return d.toLocaleDateString('tr-TR', { day: '2-digit', month: '2-digit', year: 'numeric' });
}

function getTodayIso() {
    const now = new Date();
    const y = now.getFullYear();
    const m = String(now.getMonth() + 1).padStart(2, '0');
    const d = String(now.getDate()).padStart(2, '0');
    return `${y}-${m}-${d}`;
}

function escapeHtml(str) {
    if (str === null || str === undefined) return '';
    return String(str)
        .replace(/&/g, '&amp;')
        .replace(/</g, '&lt;')
        .replace(/>/g, '&gt;')
        .replace(/"/g, '&quot;')
        .replace(/'/g, '&#39;');
}

function escapeAttr(str) {
    return escapeHtml(str).replace(/\\/g, '\\\\');
}

// ==================== TRAINER CUSTOM PROGRAM EDITOR & LIBRARY ====================

const PE_DAYS_OF_WEEK = ['Pazartesi', 'Salı', 'Çarşamba', 'Perşembe', 'Cuma', 'Cumartesi', 'Pazar'];
const PE_SET_OPTIONS = ['1', '2', '3', '4', '5', '6', '8', '10'];
const PE_EXERCISE_GROUPS = [
    {
        group: 'Göğüs',
        items: [
            'Barbell Bench Press',
            'Incline Dumbbell Press',
            'Decline Bench Press',
            'Chest Press Makinesi',
            'Dumbbell Fly',
            'Cable Crossover',
            'Push-Up (Şınav)',
            'Incline Push-Up',
            'Wall Push-Up (Duvar Şınavı)',
            'Chest Dips'
        ]
    },
    {
        group: 'Sırt',
        items: [
            'Lat Pulldown (Geniş Tutuş)',
            'Pull-Up / Barfiks',
            'Seated Cable Row',
            'Barbell Row',
            'One-Arm Dumbbell Row',
            'Seated Row Makinesi',
            'T-Bar Row',
            'Straight Arm Pulldown',
            'Face Pull',
            'Hyperextension (Bel)'
        ]
    },
    {
        group: 'Bacak & Kalça',
        items: [
            'Barbell Back Squat',
            'Goblet Squat',
            'Box / Sandalye Squat (Destekli)',
            'Leg Press',
            'Bulgarian Split Squat',
            'Walking Lunges',
            'Romanian Deadlift (RDL)',
            'Hip Thrust',
            'Glute Bridge',
            'Leg Extension',
            'Leg Curl',
            'Seated Leg Curl',
            'Dumbbell Step-Up',
            'Standing Calf Raise'
        ]
    },
    {
        group: 'Omuz',
        items: [
            'Overhead Barbell Press',
            'Seated Dumbbell Shoulder Press',
            'Arnold Press',
            'Dumbbell Lateral Raise',
            'Cable Lateral Raise',
            'Front Raise',
            'Rear Delt Fly (Arka Omuz)',
            'Dumbbell Shrug'
        ]
    },
    {
        group: 'Biceps & Triceps',
        items: [
            'EZ-Bar Biceps Curl',
            'Dumbbell Biceps Curl',
            'Hammer Curl',
            'Preacher Curl',
            'Rope Triceps Pushdown',
            'Overhead Dumbbell Extension',
            'Skull Crusher',
            'Triceps Bench Dips',
            'Cable Triceps + Biceps Süperset'
        ]
    },
    {
        group: 'Karın & Core',
        items: [
            'Plank',
            'Weighted Plank',
            'Side Plank',
            'Incline Plank (Sehpa Destekli)',
            'Hanging Knee Raise',
            'Bicycle Crunch',
            'Russian Twist',
            'Cable Crunch',
            'Cable Woodchopper',
            'Dead Bug',
            'Bird-Dog (Diz Üstü Denge)',
            'Mountain Climbers'
        ]
    },
    {
        group: 'Kardiyo & Fonksiyonel',
        items: [
            'Eğimli Yürüyüş (Incline Treadmill)',
            'Tempolu Yürüyüş',
            'Orta Tempo Koşu',
            'Eliptik Bisiklet',
            'Yatay (Recumbent) Bisiklet',
            'Bisiklet İnterval (HIIT)',
            'Kürek (Rowing Machine) İnterval',
            'Kettlebell Swing',
            'Dumbbell Thruster',
            'Farmer\'s Walk',
            'Dinamik Esneme & Mobilite'
        ]
    }
];

const PE_ALL_KNOWN_EXERCISES = new Set(PE_EXERCISE_GROUPS.flatMap(g => g.items));

function parsePlanDaysSafe(weeklyPlanJson) {
    try {
        const parsed = weeklyPlanJson ? JSON.parse(weeklyPlanJson) : [];
        if (!Array.isArray(parsed)) return [];
        return parsed.map(d => ({
            day: d.day || 'Pazartesi',
            focus: d.focus || '',
            exercises: Array.isArray(d.exercises) && d.exercises.length > 0
                ? d.exercises.map(ex => ({
                    name: ex.name || '',
                    isCustomName: Boolean(ex.name && !PE_ALL_KNOWN_EXERCISES.has(ex.name)),
                    sets: String(ex.sets || '3'),
                    reps: String(ex.reps || '10-12'),
                    rest: String(ex.rest || '60 sn')
                }))
                : [createEmptyExercise()]
        }));
    } catch {
        return [];
    }
}

function createEmptyExercise() {
    return {
        name: 'Barbell Bench Press',
        isCustomName: false,
        sets: '4',
        reps: '10-12',
        rest: '60 sn'
    };
}

function createEmptyDay(index = 0) {
    const used = new Set((state.programEditor.days || []).map(d => d.day));
    const nextDay = PE_DAYS_OF_WEEK.find(d => !used.has(d)) || PE_DAYS_OF_WEEK[index % PE_DAYS_OF_WEEK.length];
    return {
        day: nextDay,
        focus: '',
        exercises: [createEmptyExercise()]
    };
}

function renderTrainerCustomProgramsSection(container) {
    const list = state.trainerPrograms || [];
    const members = state.trainerPortal?.members || [];

    if (list.length === 0) {
        container.innerHTML = `
            <div class="panel" style="padding:18px 20px;display:flex;align-items:center;justify-content:space-between;gap:14px;flex-wrap:wrap;border-color:rgba(168,85,247,0.32);">
                <div>
                    <h3 style="font-size:1rem;color:#e9d5ff;">✨ Benim Oluşturduğum Özel Programlar</h3>
                    <p class="panel-desc" style="margin-top:3px;">Henüz özel program şablonu oluşturmadınız. "Yeni Program Oluştur" butonuyla sıfırdan program hazırlayıp sporcularınıza atayabilirsiniz.</p>
                </div>
                <button class="btn btn-secondary btn-sm" onclick="openTrainerProgramEditor({ mode: 'create-template' })">+ İlk Programımı Oluştur</button>
            </div>
        `;
        return;
    }

    const memberOptions = members.map(m =>
        `<option value="${m.id}">${escapeHtml(m.fullName)}</option>`
    ).join('');

    container.innerHTML = `
        <div class="panel" style="border-color:rgba(168,85,247,0.32);">
            <div class="panel-header" style="margin-bottom:4px;">
                <div>
                    <h3 style="color:#e9d5ff;">✨ Benim Oluşturduğum Özel Programlar (${list.length})</h3>
                    <p class="panel-desc">Kendi hazırladığınız program şablonlarını düzenleyebilir veya tek tıkla sporcularınıza atayabilirsiniz.</p>
                </div>
            </div>
            <div class="trainer-custom-prog-grid">
                ${list.map(p => {
                    const daysCount = p.daysPerWeek || parsePlanDaysSafe(p.weeklyPlanJson).length;
                    return `
                        <div class="trainer-custom-card">
                            <div style="display:flex;align-items:center;justify-content:space-between;gap:8px;">
                                <span class="badge badge-purple">${escapeHtml(p.code)}</span>
                                <span class="badge badge-info">Haftada ${daysCount} Gün</span>
                            </div>
                            <h4>${escapeHtml(p.name)}</h4>
                            <p class="panel-desc" style="font-size:0.82rem;">${escapeHtml(p.goal)}</p>
                            <div style="display:flex;gap:6px;flex-wrap:wrap;">
                                <span class="badge badge-neutral">${escapeHtml(p.difficulty)}</span>
                            </div>
                            ${members.length > 0 ? `
                                <div class="assign-inline-row">
                                    <select id="assignSel_${p.id}">
                                        ${memberOptions}
                                    </select>
                                    <button type="button" class="btn btn-primary btn-xs" onclick="assignTemplateToStudent(${p.id})">Sporcuya Ata</button>
                                </div>
                            ` : ''}
                            <div class="trainer-custom-card-actions">
                                <button type="button" class="btn btn-secondary btn-xs" onclick="openTrainerProgramEditor({ mode: 'edit-template', templateId: ${p.id} })">Düzenle</button>
                                <button type="button" class="btn btn-ghost btn-xs" style="color:#fca5a5;" onclick="confirmDelete('trainer-program', ${p.id}, '${escapeAttr(p.name)}')">Sil</button>
                            </div>
                        </div>
                    `;
                }).join('')}
            </div>
        </div>
    `;
}

function populateEditorTemplateDropdown() {
    const sel = document.getElementById('peTemplateSelect');
    if (!sel) return;
    const parts = ['<option value="">📋 Hazır Şablondan Yükle...</option>'];

    if ((state.trainerPrograms || []).length > 0) {
        parts.push('<optgroup label="Benim Özel Programlarım">');
        state.trainerPrograms.forEach(p => {
            parts.push(`<option value="tpl:${p.id}">✨ ${escapeHtml(p.name)} (${p.daysPerWeek} Gün)</option>`);
        });
        parts.push('</optgroup>');
    }

    if ((state.programs || []).length > 0) {
        parts.push('<optgroup label="Varsayılan VKİ Program Şablonları">');
        state.programs.forEach(p => {
            parts.push(`<option value="bmi:${p.id}">${escapeHtml(p.bmiCategoryLabel)} — ${escapeHtml(p.name)}</option>`);
        });
        parts.push('</optgroup>');
    }

    sel.innerHTML = parts.join('');
    sel.value = '';
}

function fillProgramEditorFields(prog) {
    document.getElementById('peProgramName').value = prog?.name || '';
    document.getElementById('peProgramGoal').value = prog?.goal || '';
    const diffEl = document.getElementById('peProgramDifficulty');
    if (diffEl) {
        const val = prog?.difficulty || 'Orta Seviye';
        const hasOpt = Array.from(diffEl.options).some(o => o.value === val);
        if (!hasOpt && val) {
            const opt = document.createElement('option');
            opt.value = val;
            opt.textContent = val;
            diffEl.appendChild(opt);
        }
        diffEl.value = val;
    }
    document.getElementById('peNutritionAdvice').value = prog?.nutritionAdvice || '';
    document.getElementById('peNotes').value = prog?.notes || '';

    const days = parsePlanDaysSafe(prog?.weeklyPlanJson);
    state.programEditor.days = days.length > 0 ? days : [createEmptyDay(0)];
    renderProgramEditorDays();
}

async function openTrainerProgramEditor({ mode = 'member', memberId = null, templateId = null } = {}) {
    populateEditorTemplateDropdown();
    const saveTplWrap = document.getElementById('peSaveTemplateWrap');
    const saveTplCheck = document.getElementById('peSaveAsTemplate');
    const resetBtn = document.getElementById('peResetDefaultBtn');
    const submitBtn = document.getElementById('peSubmitBtn');
    if (saveTplCheck) saveTplCheck.checked = false;

    state.programEditor = {
        mode,
        memberId,
        memberName: '',
        hasCustomProgram: false,
        templateId,
        days: []
    };

    if (mode === 'member') {
        try {
            const detail = await apiRequest(`/api/portal/trainer/members/${memberId}/program`);
            const m = detail.member;
            const p = detail.program;
            state.programEditor.memberName = m.fullName;
            state.programEditor.hasCustomProgram = Boolean(m.hasCustomProgram || p?.custom);

            document.getElementById('peModalTitle').textContent = `${m.fullName} — Antrenman Programı`;
            document.getElementById('peModalSubtitle').textContent = state.programEditor.hasCustomProgram
                ? 'Bu sporcunun özel programını düzenleyebilir, yeni hareketler ekleyebilir veya sıfırdan yeni program oluşturabilirsiniz.'
                : 'Mevcut VKİ programını sporcuya özel düzenleyebilir veya "Sıfırdan Yeni Program" ile yeni bir plan oluşturabilirsiniz.';
            if (submitBtn) submitBtn.textContent = 'Programı Kaydet ve Sporcuya Uygula';
            if (saveTplWrap) saveTplWrap.classList.remove('hidden');
            if (resetBtn) resetBtn.classList.toggle('hidden', !state.programEditor.hasCustomProgram);

            fillProgramEditorFields(p);
            openModal('trainerProgramModal');
        } catch (err) {
            showToast('Program Yüklenemedi', err.message, 'error');
        }
    } else if (mode === 'edit-template') {
        const tpl = (state.trainerPrograms || []).find(p => p.id === templateId);
        if (!tpl) return;
        document.getElementById('peModalTitle').textContent = `Program Şablonunu Düzenle — ${tpl.name}`;
        document.getElementById('peModalSubtitle').textContent = 'Hareketleri, set, tekrar ve dinlenme bilgilerini güncelleyin.';
        if (submitBtn) submitBtn.textContent = 'Değişiklikleri Kaydet';
        if (saveTplWrap) saveTplWrap.classList.add('hidden');
        if (resetBtn) resetBtn.classList.add('hidden');

        fillProgramEditorFields(tpl);
        openModal('trainerProgramModal');
    } else {
        document.getElementById('peModalTitle').textContent = 'Yeni Antrenman Programı Oluştur';
        document.getElementById('peModalSubtitle').textContent = 'Sıfırdan kendi program şablonunuzu oluşturun, ardından sporcularınıza atayın.';
        if (submitBtn) submitBtn.textContent = 'Yeni Programı Oluştur';
        if (saveTplWrap) saveTplWrap.classList.add('hidden');
        if (resetBtn) resetBtn.classList.add('hidden');

        startBlankProgramInEditor(false);
        openModal('trainerProgramModal');
    }

    const body = document.querySelector('#trainerProgramModal .modal-body');
    if (body) body.scrollTop = 0;
}

function startBlankProgramInEditor(notify = true) {
    document.getElementById('peProgramName').value = state.programEditor.mode === 'member' && state.programEditor.memberName
        ? `${state.programEditor.memberName} — Özel Program`
        : '';
    document.getElementById('peProgramGoal').value = '';
    document.getElementById('peProgramDifficulty').value = 'Orta Seviye';
    document.getElementById('peNutritionAdvice').value = '';
    document.getElementById('peNotes').value = '';
    state.programEditor.days = [
        {
            day: 'Pazartesi',
            focus: 'Göğüs & Triceps (İtiş)',
            exercises: [createEmptyExercise()]
        }
    ];
    renderProgramEditorDays();
    if (notify) {
        showToast('Yeni Program', 'Sıfırdan yeni program taslağı açıldı. Gün ve hareketleri ekleyebilirsiniz.', 'info', 3000);
    }
}

function loadTemplateIntoEditor(key) {
    if (!key) return;
    const [kind, rawId] = key.split(':');
    const id = parseInt(rawId, 10);
    const list = kind === 'tpl' ? (state.trainerPrograms || []) : (state.programs || []);
    const found = list.find(p => p.id === id);
    if (!found) return;

    fillProgramEditorFields(found);
    document.getElementById('peTemplateSelect').value = '';
    showToast('Şablon Yüklendi', `"${found.name}" editöre yüklendi. İstediğiniz gibi düzenleyip kaydedebilirsiniz.`, 'info', 3500);
}

function buildExerciseSelectHtml(ex, dayIdx, exIdx) {
    const isCustom = ex.isCustomName || (ex.name && !PE_ALL_KNOWN_EXERCISES.has(ex.name));
    const groupsHtml = PE_EXERCISE_GROUPS.map(g => `
        <optgroup label="${escapeAttr(g.group)}">
            ${g.items.map(item => `
                <option value="${escapeAttr(item)}" ${(!isCustom && ex.name === item) ? 'selected' : ''}>${escapeHtml(item)}</option>
            `).join('')}
        </optgroup>
    `).join('');

    return `
        <div class="pe-exercise-select-wrap">
            <select onchange="handleEditorExerciseSelect(${dayIdx}, ${exIdx}, this)">
                ${groupsHtml}
                <option value="__CUSTOM__" ${isCustom ? 'selected' : ''}>✏️ Özel Hareket Yaz...</option>
            </select>
            ${isCustom ? `
                <input type="text"
                       placeholder="Özel hareket adını yazın..."
                       value="${escapeAttr(ex.name)}"
                       oninput="updateEditorExerciseField(${dayIdx}, ${exIdx}, 'name', this.value)">
            ` : ''}
        </div>
    `;
}

function buildSetSelectHtml(setsValue, dayIdx, exIdx) {
    const val = String(setsValue || '3');
    const options = PE_SET_OPTIONS.includes(val) ? PE_SET_OPTIONS : [val, ...PE_SET_OPTIONS];
    return `
        <select onchange="updateEditorExerciseField(${dayIdx}, ${exIdx}, 'sets', this.value)">
            ${options.map(s => `<option value="${escapeAttr(s)}" ${s === val ? 'selected' : ''}>${escapeHtml(s)} Set</option>`).join('')}
        </select>
    `;
}

function renderProgramEditorDays() {
    const container = document.getElementById('peDaysContainer');
    const summaryEl = document.getElementById('peSummaryText');
    if (!container) return;

    const days = state.programEditor.days || [];
    const totalExercises = days.reduce((sum, d) => sum + (d.exercises ? d.exercises.length : 0), 0);
    if (summaryEl) {
        summaryEl.textContent = `${days.length} antrenman günü • Toplam ${totalExercises} hareket`;
    }

    if (days.length === 0) {
        container.innerHTML = `<div class="empty-state" style="padding:24px;"><p>Henüz gün eklenmedi. "+ Gün Ekle" butonuna tıklayarak başlayın.</p></div>`;
        return;
    }

    container.innerHTML = days.map((day, dIdx) => `
        <div class="pe-day-card">
            <div class="pe-day-header">
                <select onchange="updateEditorDayField(${dIdx}, 'day', this.value)">
                    ${PE_DAYS_OF_WEEK.map(dName => `
                        <option value="${escapeAttr(dName)}" ${day.day === dName ? 'selected' : ''}>${escapeHtml(dName)}</option>
                    `).join('')}
                </select>
                <input type="text"
                       list="peFocusList"
                       placeholder="Bölge / Odak (Örn: Göğüs & Triceps)"
                       value="${escapeAttr(day.focus)}"
                       oninput="updateEditorDayField(${dIdx}, 'focus', this.value)">
                <button type="button" class="btn-icon danger" title="Bu Günü Sil" onclick="removeEditorDay(${dIdx})">
                    <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" width="15" height="15">
                        <polyline points="3 6 5 6 21 6"/>
                        <path d="M19 6l-1 14a2 2 0 0 1-2 2H8a2 2 0 0 1-2-2L5 6"/>
                        <path d="M10 11v6M14 11v6"/>
                    </svg>
                </button>
            </div>

            <div class="pe-exercise-head">
                <span>Hareket Seçimi</span>
                <span>Set</span>
                <span>Tekrar / Süre</span>
                <span>Dinlenme</span>
                <span></span>
            </div>

            <div class="pe-exercises-list">
                ${(day.exercises || []).map((ex, eIdx) => `
                    <div class="pe-exercise-row">
                        ${buildExerciseSelectHtml(ex, dIdx, eIdx)}
                        ${buildSetSelectHtml(ex.sets, dIdx, eIdx)}
                        <input type="text"
                               list="peRepsList"
                               placeholder="Örn: 10-12"
                               value="${escapeAttr(ex.reps)}"
                               oninput="updateEditorExerciseField(${dIdx}, ${eIdx}, 'reps', this.value)">
                        <input type="text"
                               list="peRestList"
                               placeholder="Örn: 60 sn"
                               value="${escapeAttr(ex.rest)}"
                               oninput="updateEditorExerciseField(${dIdx}, ${eIdx}, 'rest', this.value)">
                        <button type="button" class="btn-icon danger" title="Hareketi Sil" onclick="removeEditorExercise(${dIdx}, ${eIdx})">&times;</button>
                    </div>
                `).join('')}
            </div>

            <div class="pe-day-footer">
                <button type="button" class="btn btn-secondary btn-xs" onclick="addEditorExercise(${dIdx})">+ Hareket Ekle</button>
            </div>
        </div>
    `).join('');
}

function addEditorDay() {
    state.programEditor.days.push(createEmptyDay(state.programEditor.days.length));
    renderProgramEditorDays();
}

function removeEditorDay(dayIdx) {
    if (state.programEditor.days.length <= 1) {
        return showToast('Uyarı', 'Programda en az 1 antrenman günü bulunmalıdır.', 'warning');
    }
    state.programEditor.days.splice(dayIdx, 1);
    renderProgramEditorDays();
}

function updateEditorDayField(dayIdx, field, val) {
    if (!state.programEditor.days[dayIdx]) return;
    state.programEditor.days[dayIdx][field] = val;
}

function addEditorExercise(dayIdx) {
    if (!state.programEditor.days[dayIdx]) return;
    state.programEditor.days[dayIdx].exercises.push(createEmptyExercise());
    renderProgramEditorDays();
}

function removeEditorExercise(dayIdx, exIdx) {
    const day = state.programEditor.days[dayIdx];
    if (!day) return;
    if (day.exercises.length <= 1) {
        return showToast('Uyarı', 'Her günde en az 1 hareket olmalıdır.', 'warning');
    }
    day.exercises.splice(exIdx, 1);
    renderProgramEditorDays();
}

function handleEditorExerciseSelect(dayIdx, exIdx, selectEl) {
    const ex = state.programEditor.days[dayIdx]?.exercises?.[exIdx];
    if (!ex) return;
    if (selectEl.value === '__CUSTOM__') {
        ex.isCustomName = true;
        if (PE_ALL_KNOWN_EXERCISES.has(ex.name)) {
            ex.name = '';
        }
        renderProgramEditorDays();
    } else {
        ex.isCustomName = false;
        ex.name = selectEl.value;
        renderProgramEditorDays();
    }
}

function updateEditorExerciseField(dayIdx, exIdx, field, val) {
    const ex = state.programEditor.days[dayIdx]?.exercises?.[exIdx];
    if (!ex) return;
    ex[field] = val;
}

async function submitTrainerProgramEditor(event) {
    event.preventDefault();
    const name = document.getElementById('peProgramName').value.trim();
    if (name.length < 2) {
        return showToast('Eksik Bilgi', 'Lütfen geçerli bir program adı girin.', 'warning');
    }

    const days = (state.programEditor.days || []).map(d => ({
        day: d.day,
        focus: (d.focus || '').trim() || 'Genel Antrenman',
        exercises: (d.exercises || [])
            .filter(ex => (ex.name || '').trim().length > 0)
            .map(ex => ({
                name: ex.name.trim(),
                sets: String(ex.sets || '3').trim(),
                reps: String(ex.reps || '10-12').trim(),
                rest: String(ex.rest || '60 sn').trim()
            }))
    }));

    if (days.length === 0 || days.some(d => d.exercises.length === 0)) {
        return showToast('Eksik Hareket', 'Her antrenman gününde en az 1 hareket adı bulunmalıdır.', 'warning');
    }

    const payload = {
        name,
        goal: document.getElementById('peProgramGoal').value.trim(),
        difficulty: document.getElementById('peProgramDifficulty').value,
        nutritionAdvice: document.getElementById('peNutritionAdvice').value.trim(),
        notes: document.getElementById('peNotes').value.trim(),
        days,
        saveAsTemplate: Boolean(document.getElementById('peSaveAsTemplate')?.checked)
    };

    const { mode, memberId, templateId } = state.programEditor;
    try {
        if (mode === 'member') {
            const res = await apiRequest(`/api/portal/trainer/members/${memberId}/program`, {
                method: 'PUT',
                body: JSON.stringify(payload)
            });
            closeModal('trainerProgramModal');
            showToast('Program Kaydedildi', res.message || 'Sporcunun programı başarıyla güncellendi.', 'success', 5500);
        } else if (mode === 'edit-template') {
            await apiRequest(`/api/portal/trainer/programs/${templateId}`, {
                method: 'PUT',
                body: JSON.stringify(payload)
            });
            closeModal('trainerProgramModal');
            showToast('Şablon Güncellendi', `"${name}" programı güncellendi.`, 'success');
        } else {
            await apiRequest('/api/portal/trainer/programs', {
                method: 'POST',
                body: JSON.stringify(payload)
            });
            closeModal('trainerProgramModal');
            showToast('Program Oluşturuldu', `"${name}" Program Kütüphanenize eklendi. Artık sporcularınıza atayabilirsiniz.`, 'success', 5500);
        }
        await loadTrainerPortalData();
    } catch (err) {
        showToast('Kayıt Hatası', err.message, 'error');
    }
}

async function resetStudentToDefaultProgram() {
    const { memberId, memberName } = state.programEditor;
    if (!memberId) return;
    if (!confirm(`"${memberName}" adlı sporcunun özel programını kaldırıp varsayılan VKİ programına dönmek istediğinize emin misiniz?`)) {
        return;
    }
    try {
        const res = await apiRequest(`/api/portal/trainer/members/${memberId}/program`, {
            method: 'DELETE'
        });
        closeModal('trainerProgramModal');
        showToast('Varsayılan Programa Dönüldü', res.message || 'Sporcu varsayılan VKİ programına döndürüldü.', 'info');
        await loadTrainerPortalData();
    } catch (err) {
        showToast('Hata', err.message, 'error');
    }
}

async function assignTemplateToStudent(templateId) {
    const tpl = (state.trainerPrograms || []).find(p => p.id === templateId);
    const sel = document.getElementById(`assignSel_${templateId}`);
    if (!tpl || !sel || !sel.value) return;

    const memberId = parseInt(sel.value, 10);
    const member = (state.trainerPortal?.members || []).find(m => m.id === memberId);
    const days = parsePlanDaysSafe(tpl.weeklyPlanJson).map(d => ({
        day: d.day,
        focus: d.focus,
        exercises: d.exercises.map(ex => ({
            name: ex.name,
            sets: ex.sets,
            reps: ex.reps,
            rest: ex.rest
        }))
    }));

    try {
        await apiRequest(`/api/portal/trainer/members/${memberId}/program`, {
            method: 'PUT',
            body: JSON.stringify({
                name: tpl.name,
                goal: tpl.goal,
                difficulty: tpl.difficulty,
                nutritionAdvice: tpl.nutritionAdvice,
                notes: tpl.notes || '',
                days,
                saveAsTemplate: false
            })
        });
        showToast('Program Atandı', `"${tpl.name}" programı ${member ? member.fullName : 'sporcuya'} başarıyla atandı!`, 'success', 5000);
        await loadTrainerPortalData();
    } catch (err) {
        showToast('Atama Hatası', err.message, 'error');
    }
}
