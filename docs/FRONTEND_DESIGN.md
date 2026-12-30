# Frontend Design & Architecture — SpendWise

| Attribute | Details |
| :--- | :--- |
| **System** | SpendWise — Smart Expense Management & Analytics System |
| **Frontend Stack** | React `19.3.1`, Vite `8.4.6`, JavaScript, Plain CSS (CSS Variables), React Router `7.18.8`, Axios `1.23.0`, Recharts `3.11.3`, Lucide React `1.96.0` |
| **Document Version** | 2.0.0 |
| **Status** | Phase 7.1 — Premium UI/UX Redesign Complete (Pending Review) |
| **Last Updated** | 2026-12-30 |

---

## 1. Brand Identity & Design System

SpendWise uses an original fintech design system implemented with zero-runtime-overhead CSS custom properties across [tokens.css](../frontend/src/styles/tokens.css), [global.css](../frontend/src/styles/global.css), and [landing.css](../frontend/src/styles/landing.css).

### Color Palette
| Token / Role | Hex | Usage |
| :--- | :--- | :--- |
| **Midnight Navy** | `#0B1628` | Hero canvas, authenticated sidebar rail, balance hero card, dark footer, SVG logo mark |
| **Royal Blue** | `#2563EB` | Secondary CTAs, active FAQ header, interactive focus rings, trend charts |
| **Emerald** | `#059669` | Primary brand actions, income cues, active accents |
| **Teal** | `#14B8A6` | Active navigation accent, gradient partner in hero accent and monogram |
| **Soft Ivory** | `#F8FAFC` | Light-mode canvas (`#F1F5F9` alternating tinted section bands, `#FFFFFF` cards) |
| **Amber** | `#F59E0B` | Warning indicators, budget threshold states, sample-data pill highlights |

### Typography & Precision Formatting
- **Display Font:** `Plus Jakarta Sans` (with geometric system fallbacks so pages stay fast and offline-safe).
- **Body / UI Font:** `Inter` (loaded with `display=swap` and clean system fallbacks).
- **Financial Numbers:** `font-variant-numeric: tabular-nums` enforced on KPIs, ledger tables, budgets, chart legends, and previews.
- **Brand Assets:** Original geometric SVG monogram in [BrandLogo.jsx](../frontend/src/components/ui/BrandLogo.jsx) and matching [favicon.svg](../frontend/public/favicon.svg).

### Theme Modes (`Light` / `Dark` / `System`)
- Implemented via [ThemeContext.jsx](../frontend/src/context/ThemeContext.jsx) with an inline zero-flash initializer in [index.html](../frontend/index.html).
- Authenticated theme changes synchronize with `PUT /api/v1/profile`.
- `spendwise_theme` is the **only** key stored in `localStorage`; session and CSRF credentials never enter Web Storage.

---

## 2. Landing Page Architecture & Alternating Rhythm

Inspired by high-clarity commercial SaaS storytelling principles (with 100% original SpendWise identity, copy, layout, and visuals):

1. **Sticky Header (`PublicLayout`):** Frosted Midnight Navy bar with active section highlighting via `IntersectionObserver`, anchor links (`Features`, `How It Works`, `Analytics`, `FAQ`), theme switcher, `Login`, `Try Live Demo`, and an accessible mobile drawer with solid backdrop scrim and `Escape` dismissal.
2. **Hero Band (Midnight Navy):** Headline (`"Understand your money. Make every rupee count."`) and CTAs render **first on both desktop and mobile**, animated gradient accent text (motion-safe), dashed concentric orbit geometry, subtle grid background, and a layered illustrative overview card with clearly positioned floating `Sample Savings` and `Dining Budget` indicators. All illustrative metrics are explicitly marked **Sample Data**.
3. **Product Walkthrough Band (Crisp White):** Interactive tabbed walkthrough (`ProductShowcase`) covering Dashboard Overview, Transactions, Budgets, Analytics, and Reports & CSV with sample UI previews.
4. **Core Capabilities Bento Grid (Soft Ivory Band):** Staggered 12-column bento cards covering Expense Tracking, Income Management, Monthly Budgets, Category Management, Financial Analytics, Secure Accounts, and CSV Reporting—each with an embedded mini-preview widget.
5. **How SpendWise Works (Midnight Navy):** Connected 4-step journey (`Create your account` → `Record income & expenses` → `Set monthly budgets` → `Review financial insights`).
6. **Financial Analytics Showcase (Crisp White):** Interactive Recharts sample-data views (`Spending Trends`, `Category Breakdown`, `Monthly Summaries`, `Budget Utilization`) clearly labeled as illustrative sample data.
7. **Security & Engineering Band (Soft Ivory Band):** Truthful summary of implemented application safeguards (HttpOnly session auth, BCrypt hashing, CSRF protection, user ownership scoping, isolated temporary demo accounts) alongside the verified technology stack (`Java 21`, `Spring Boot 4.1`, `React 19`, `MariaDB 11.4`, `37 REST APIs`, `Flyway`, `JUnit 5`, `Vitest`).
8. **FAQ Accordion (Crisp White):** 2-column independent CSS `grid-template-rows` animated accordion answering 8 truthful product questions with `aria-expanded` / `aria-controls`.
9. **Final CTA & Footer (Midnight Navy / Deep Navy):** Direct `Try Interactive Demo` & `Create Account` actions, verified GitHub repository link (`https://github.com/DalviYash25/spendwise`), and developer credit for **Yash Ravindra Dalvi** (`https://github.com/DalviYash25`).
10. **Floating Back-to-Top Button:** Accessible circular control appearing after scrolling past `360px`.

---

## 3. Authenticated Application Refinements

- **Sidebar Rail (`AppLayout`):** Midnight Navy fixed rail (`256px` expanded / `76px` collapsed) with teal active bar indicator, grouped section labels (`Workspace`, `Account`), responsive slide-over drawer, and per-route document title updates (`usePageTitle`).
- **Split Auth Shell (`AuthLayout`):** Midnight Navy brand highlight panel on desktop with clean mobile-first form panel.
- **Dashboard (`DashboardPage`):** Personalized greeting from `user.fullName`, distinctive Midnight Navy **All-Time Available Balance** hero card with inline `Add Income` / `Add Expense` quick actions (passing `initialValues={{ type }}` to `TransactionModal`), clear separation between all-time totals and selected-month metrics, enhanced Recharts tooltips/legends, and slim progress bars inside Budget Alerts.
- **Core Pages (`Transactions`, `Categories`, `Budgets`, `Analytics`, `Reports`, `Settings`, `NotFound`):** Unified card radius/elevation, hover transitions, smooth modal/toast entrances, styled 404 screen, and full preservation of all 37 `/api/v1/` endpoint integrations.

---

## 4. Motion System & Accessibility

| Technique | Implementation |
| :--- | :--- |
| **Scroll Reveals** | [useRevealOnScroll.js](../frontend/src/hooks/useRevealOnScroll.js) using `IntersectionObserver` + scroll safety sweep + `1.6s` fallback so fast scrolling never leaves sections invisible |
| **Accordion Expansion** | Pure CSS `grid-template-rows: 0fr → 1fr` transition (`280ms`) |
| **Hero Accent & Bars** | Lightweight CSS `@keyframes` (`spendwise-accent-shift`, `spendwise-bar-rise`, `spendwise-float`) |
| **Modals, Dropdowns, Toasts** | Subtle CSS enter keyframes (`spendwise-modal-in`, `spendwise-pop`, `spendwise-toast-in`) |
| **Budget Progress Bars** | `width` transition (`520ms` ease-out), visually capped at `100%` with exact utilization shown in text & `aria-valuetext` |
| **Reduced Motion** | `@media (prefers-reduced-motion: reduce)` collapses animation/transition durations and immediately reveals all `[data-reveal]` elements |

---

## 5. Component Architecture

```text
frontend/src/
├── components/
│   ├── charts/        # ChartContainer (accessible title, subtitle, sr-only summary)
│   ├── feedback/      # LoadingSkeleton, KpiSkeletonGrid, EmptyState, ErrorState, DemoBanner
│   ├── forms/         # TransactionModal, CategoryModal, BudgetModal, CopyBudgetsModal
│   ├── landing/       # ProductShowcase, AnalyticsShowcase, FaqSection
│   ├── routing/       # ProtectedRoute
│   └── ui/            # BrandLogo, BackToTopButton, CategoryIcon, ThemeToggle, StatusBadge,
│                      # KpiCard, Pagination, Modal (focus trap + Escape + restore), ConfirmDialog
├── context/           # ThemeContext, ToastContext, AuthContext
├── hooks/             # useDebounce, useRevealOnScroll, usePageTitle
├── layouts/           # PublicLayout, AuthLayout, AppLayout
├── pages/             # Lazy-loaded routes (Landing, Login, Register, Dashboard, Transactions,
│                      # Categories, Budgets, Analytics, Reports, Settings, NotFound)
├── services/          # apiClient + 8 domain service modules (all 37 /api/v1/ endpoints)
├── styles/            # tokens.css, global.css, landing.css
├── test/              # 6 Vitest test suites (27 automated tests)
└── utils/             # constants.js, format.js, validation.js, errorUtils.js
```

---

## 6. Verified Test & Browser QA Summary (Phase 7.1)

- **Backend (`mvnw.cmd -B test`):** `103/103` passed (`0` failures, `0` errors, `0` skipped) against MariaDB `11.4` (`spendwise_test`). *(Note: `clean verify` hit a Windows file lock on the already-running backend JAR on port `8080`, which was intentionally left running untouched for manual review.)*
- **Frontend (`npm test`):** `6/6` files, `27/27` tests passed (including landing navigation, showcase tabs, FAQ accordion, analytics view toggles, mobile drawer Escape, and `prefers-reduced-motion` reveal checks).
- **Lint & Production Build:** `npm run lint` (`0` errors) and `npm run build` (`8.64s`, clean route-level code splitting).
- **Live Browser Verification (`http://localhost:5173/` → `http://localhost:8080`):**
  - Zero console errors and zero unexpected 4xx/5xx API failures (only expected unauthenticated `401` on `/api/v1/auth/me` and benign `ERR_ABORTED` cancellations during rapid navigation).
  - Zero horizontal overflow at all 5 required viewports: `1440×900`, `1280×800`, `768×1024`, `390×844`, and `360×800`.
  - All `22/22` `[data-reveal]` landing sections became visible on scroll.
  - All pending Phase 7 acceptance checks verified live: INR read-only currency handling, live Budget Create/Edit/Copy Month/Delete, Profile update reflected on Dashboard, Interactive Demo Reset (`59` transactions, `6` budgets), Theme persistence across reload, and standard-account password change revoking active session & redirecting to `/login`.

---

## 7. Known Limitations

- Public landing previews and the analytics showcase use clearly labeled **static synthetic sample data** for unauthenticated visitors.
- All ledger amounts are stored and displayed strictly in **INR (`₹`)**; currency conversion is not supported, so Settings keeps ledger currency read-only.
- PDF export is not exposed because only UTF-8 formula-safe CSV export is implemented on the backend.
- Recharts converts exact decimal strings to numbers solely for SVG plotting geometry; KPI cards, tables, and tooltips display exact server-computed decimal strings.
- Public landing footer links to the verified developer portfolio (`https://dalviyash25.github.io/`), GitHub repository (`https://github.com/DalviYash25/spendwise`), and developer GitHub profile (`https://github.com/DalviYash25`).
