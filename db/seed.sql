TRUNCATE TABLE check_result, control_act, helmet, check_item, employee, helmet_model
RESTART IDENTITY CASCADE;

INSERT INTO helmet_model (model_id, name) VALUES
    (1, 'VR-One'),
    (2, 'VR-One Pro');

INSERT INTO check_item (item_id, model_id, name) VALUES
    (1, 1, 'Внешний осмотр корпуса и линз'),
    (2, 1, 'Комплектность'),
    (3, 1, 'Дисплеи: битые пиксели'),
    (4, 1, 'Оптика: межзрачковое расстояние'),
    (5, 2, 'Внешний осмотр корпуса и линз'),
    (6, 2, 'Комплектность'),
    (7, 2, 'Дисплеи: битые пиксели'),
    (8, 2, 'Отслеживание положения');

INSERT INTO helmet (serial, model_id, batch) VALUES
    ('VR1-0001', 1, 'P-10'),
    ('VR1-0002', 1, 'P-10'),
    ('VRP-0001', 2, 'P-11');

INSERT INTO employee (employee_id, full_name) VALUES
    (1, 'Петров И. С.'),
    (2, 'Сидорова А. В.');

INSERT INTO control_act (act_id, serial, act_date, inspector_id, decision) VALUES
    (1, 'VR1-0001', '2026-10-20', 1, 'годен'),
    (2, 'VR1-0002', '2026-10-21', 1, 'брак'),
    (3, 'VRP-0001', '2026-10-22', 2, 'брак'),
    (4, 'VRP-0001', '2026-10-24', 2, 'годен');

INSERT INTO check_result (act_id, item_id, passed, defect) VALUES
    (1, 1, TRUE,  ''),
    (1, 2, TRUE,  ''),
    (1, 3, TRUE,  ''),
    (1, 4, TRUE,  ''),
    (2, 1, TRUE,  ''),
    (2, 2, TRUE,  ''),
    (2, 3, FALSE, '3 битых пикселя на левом дисплее'),
    (2, 4, TRUE,  ''),
    (3, 5, FALSE, 'Царапина на правой линзе'),
    (3, 6, TRUE,  ''),
    (3, 7, TRUE,  ''),
    (3, 8, TRUE,  ''),
    (4, 5, TRUE,  ''),
    (4, 6, TRUE,  ''),
    (4, 7, TRUE,  ''),
    (4, 8, TRUE,  '');

SELECT setval(pg_get_serial_sequence('helmet_model', 'model_id'), (SELECT MAX(model_id) FROM helmet_model));
SELECT setval(pg_get_serial_sequence('check_item', 'item_id'), (SELECT MAX(item_id) FROM check_item));
SELECT setval(pg_get_serial_sequence('employee', 'employee_id'), (SELECT MAX(employee_id) FROM employee));
SELECT setval(pg_get_serial_sequence('control_act', 'act_id'), (SELECT MAX(act_id) FROM control_act));