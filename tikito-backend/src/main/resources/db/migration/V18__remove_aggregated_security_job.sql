-- Aggregated security values are calculated on request, so this job no longer exists
delete from job where job_type = 'RECALCULATE_AGGREGATED_HISTORICAL_SECURITY_VALUES';
