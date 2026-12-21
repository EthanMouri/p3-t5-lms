-- Both seeded and newly confirmed enrollments use the stable course-student identifier.
UPDATE review_eligibility SET enrollment_id=CONCAT(class_id,'-',user_id)
WHERE enrollment_id IS NULL OR enrollment_id='';
