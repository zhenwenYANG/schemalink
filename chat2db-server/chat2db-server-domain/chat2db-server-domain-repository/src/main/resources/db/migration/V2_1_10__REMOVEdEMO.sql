delete from `data_source` where `alias` ='DEMO@db.sqlgpt.cn';

delete from `dashboard` where `id` in (1);

delete from `chart` where `id`<=3;

delete from `dashboard_chart_relation` where `chart_id`<=3;
