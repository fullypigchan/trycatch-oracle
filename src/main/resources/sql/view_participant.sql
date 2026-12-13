-- 참여자 = tbl_challenger 행이 있는 지원 (기업이 '서류 합격' 처리하면 생성). 'applied' 지원자는 포함하지 않는다.
-- id = challenger id, apply_id = 지원 id (참여자 액션 API는 apply_id 기준)
create or replace view view_participant as
(
select c.id,
       c.apply_id,
       c.challenger_status,
       c.created_datetime,
       c.updated_datetime,
       a.experience_program_id,
       a.member_id,
       m.member_name,
       m.member_email,
       m.member_phone,
       m.member_profile_file_id,
       im.individual_member_birth,
       im.individual_member_gender
from tbl_challenger c
JOIN tbl_apply a ON c.apply_id = a.id
JOIN tbl_member m ON a.member_id = m.id
JOIN tbl_individual_member im ON m.id = im.id
);


create or replace view view_applicant as
(
select a.id, a.experience_program_id, a.member_id, a.apply_status,
       a.created_datetime, a.updated_datetime,
       m.member_name, m.member_email, m.member_phone,
       im.individual_member_birth, im.individual_member_gender, im.individual_member_education
from tbl_apply a
         join tbl_member m on a.member_id = m.id
         join tbl_individual_member im on m.id = im.id
    );

