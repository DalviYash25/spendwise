-- =============================================================================
-- SpendWise — V2 Seed Default Category Templates (13 approved templates)
--   INCOME  (4): Salary, Freelance, Investment, Other Income
--   EXPENSE (9): Food & Dining, Groceries, Rent & Housing, Transport,
--                Utilities, Healthcare, Shopping, Entertainment, Education
--
-- Templates are strictly separate from user-owned categories.
-- Per-user cloning happens during account registration in Phase 4.
-- =============================================================================

INSERT INTO default_category_templates (name, type, icon, color_hex, sort_order, is_active)
VALUES
    -- INCOME templates (4)
    ('Salary',          'INCOME',  'briefcase',      '#16A34A', 1,  1),
    ('Freelance',       'INCOME',  'laptop',         '#0D9488', 2,  1),
    ('Investment',      'INCOME',  'trending-up',    '#2563EB', 3,  1),
    ('Other Income',    'INCOME',  'plus-circle',    '#65A30D', 4,  1),

    -- EXPENSE templates (9)
    ('Food & Dining',   'EXPENSE', 'utensils',       '#F97316', 10, 1),
    ('Groceries',       'EXPENSE', 'shopping-cart',  '#22C55E', 11, 1),
    ('Rent & Housing',  'EXPENSE', 'home',           '#3B82F6', 12, 1),
    ('Transport',       'EXPENSE', 'car',            '#06B6D4', 13, 1),
    ('Utilities',       'EXPENSE', 'zap',            '#EAB308', 14, 1),
    ('Healthcare',      'EXPENSE', 'heart-pulse',    '#EF4444', 15, 1),
    ('Shopping',        'EXPENSE', 'shopping-bag',   '#EC4899', 16, 1),
    ('Entertainment',   'EXPENSE', 'film',           '#8B5CF6', 17, 1),
    ('Education',       'EXPENSE', 'graduation-cap', '#6366F1', 18, 1);
