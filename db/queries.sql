-- 1. Проверка числа записей в таблицах
SELECT 'helmet_model' AS table_name, COUNT(*) AS rows_count FROM helmet_model
UNION ALL SELECT 'check_item', COUNT(*) FROM check_item
UNION ALL SELECT 'helmet', COUNT(*) FROM helmet
UNION ALL SELECT 'employee', COUNT(*) FROM employee
UNION ALL SELECT 'control_act', COUNT(*) FROM control_act
UNION ALL SELECT 'check_result', COUNT(*) FROM check_result;

-- 2. Шлемы с указанием модели
SELECT h.serial, m.name AS model_name, h.batch
FROM helmet h
JOIN helmet_model m ON m.model_id = h.model_id
ORDER BY h.serial;

-- 3. Акты контроля с моделью шлема и контролёром
SELECT a.act_id, a.serial, m.name AS model_name, a.act_date, e.full_name AS inspector, a.decision
FROM control_act a
JOIN helmet h ON h.serial = a.serial
JOIN helmet_model m ON m.model_id = h.model_id
JOIN employee e ON e.employee_id = a.inspector_id
ORDER BY a.act_id;

-- 4. Результаты проверок по последнему акту
SELECT r.act_id, ci.item_id, ci.name AS check_item, r.passed, r.defect
FROM check_result r
JOIN check_item ci ON ci.item_id = r.item_id
WHERE r.act_id = (SELECT MAX(act_id) FROM control_act)
ORDER BY ci.item_id;

-- 5. Сводка брака по моделям за период 2026-10-20 .. 2026-10-31
SELECT m.name AS model_name,
       COUNT(a.act_id) FILTER (
           WHERE a.decision = 'брак'
             AND a.act_date BETWEEN DATE '2026-10-20' AND DATE '2026-10-31'
       ) AS defect_acts
FROM helmet_model m
LEFT JOIN helmet h ON h.model_id = m.model_id
LEFT JOIN control_act a ON a.serial = h.serial
GROUP BY m.model_id, m.name
ORDER BY m.model_id;