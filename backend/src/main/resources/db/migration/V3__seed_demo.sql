-- Demo user (password: DemoPass123!)
INSERT INTO users (email, password_hash)
VALUES ('demo@finsight.dev', '$2a$10$EqegaS4WtxYJqPPBm63QSOQv2wvPKDRbXDrKazHAwD6TYSuWVrn2S');

-- Demo categories
INSERT INTO categories (name, type, user_id)
SELECT v.name, v.type, u.id
FROM users u
CROSS JOIN (
    VALUES
        ('Salary', 'INCOME'),
        ('Rent', 'EXPENSE'),
        ('Groceries', 'EXPENSE'),
        ('Utilities', 'EXPENSE'),
        ('Dining', 'EXPENSE')
) AS v(name, type)
WHERE u.email = 'demo@finsight.dev';

-- Demo transactions (includes a >2x Dining outlier in March for anomaly detection)
INSERT INTO transactions (type, amount, date, category_id, payment_method, description, is_fixed, user_id)
SELECT
    v.type,
    v.amount,
    v.tx_date,
    c.id,
    v.payment_method,
    v.description,
    v.is_fixed,
    u.id
FROM users u
JOIN (
    VALUES
        ('INCOME',  4800.00, DATE '2026-01-01', 'Salary',    'Bank Transfer', 'January salary',        TRUE),
        ('EXPENSE', 1500.00, DATE '2026-01-02', 'Rent',      'Bank Transfer', 'January rent',          TRUE),
        ('EXPENSE',  420.00, DATE '2026-01-12', 'Groceries', 'Card',          'January groceries',     FALSE),
        ('EXPENSE',  160.00, DATE '2026-01-15', 'Utilities', 'Bank Transfer', 'Electric and internet', TRUE),
        ('EXPENSE',  120.00, DATE '2026-01-20', 'Dining',    'Card',          'Weekend dinner',        FALSE),

        ('INCOME',  4800.00, DATE '2026-02-01', 'Salary',    'Bank Transfer', 'February salary',       TRUE),
        ('EXPENSE', 1500.00, DATE '2026-02-02', 'Rent',      'Bank Transfer', 'February rent',         TRUE),
        ('EXPENSE',  450.00, DATE '2026-02-11', 'Groceries', 'Card',          'February groceries',    FALSE),
        ('EXPENSE',  155.00, DATE '2026-02-15', 'Utilities', 'Bank Transfer', 'Electric and internet', TRUE),
        ('EXPENSE',  130.00, DATE '2026-02-22', 'Dining',    'Card',          'Bistro lunch',          FALSE),

        ('INCOME',  4800.00, DATE '2026-03-01', 'Salary',    'Bank Transfer', 'March salary',          TRUE),
        ('EXPENSE', 1500.00, DATE '2026-03-02', 'Rent',      'Bank Transfer', 'March rent',            TRUE),
        ('EXPENSE',  440.00, DATE '2026-03-10', 'Groceries', 'Card',          'March groceries',       FALSE),
        ('EXPENSE',  165.00, DATE '2026-03-15', 'Utilities', 'Bank Transfer', 'Electric and internet', TRUE),
        ('EXPENSE',  650.00, DATE '2026-03-21', 'Dining',    'Card',          'Celebration dinner',    FALSE)
) AS v(type, amount, tx_date, cat_name, payment_method, description, is_fixed) ON TRUE
JOIN categories c ON c.user_id = u.id AND c.name = v.cat_name
WHERE u.email = 'demo@finsight.dev';

-- Demo savings goal
INSERT INTO savings_goals (name, target_amount, monthly_contribution, target_date, user_id)
SELECT 'Emergency Fund', 10000.00, 800.00, DATE '2027-03-01', u.id
FROM users u
WHERE u.email = 'demo@finsight.dev';

-- Demo fallback budget
INSERT INTO budgets (period, start_date, total_income, savings_target, source, user_id)
SELECT 'MONTHLY', DATE '2026-04-01', 4800.00, 1000.00, 'FALLBACK', u.id
FROM users u
WHERE u.email = 'demo@finsight.dev';

INSERT INTO budget_allocations (budget_id, category_id, amount)
SELECT b.id, c.id, v.amount
FROM budgets b
JOIN users u ON u.id = b.user_id AND u.email = 'demo@finsight.dev'
JOIN (
    VALUES
        ('Rent',      2330.00),
        ('Groceries',  680.00),
        ('Utilities',  250.00),
        ('Dining',     540.00)
) AS v(cat_name, amount) ON TRUE
JOIN categories c ON c.user_id = u.id AND c.name = v.cat_name;
