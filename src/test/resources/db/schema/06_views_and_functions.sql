-- =====================================================================
-- 06  Views and functions that answer "who is this, and what can they see?"
-- =====================================================================

-- Every account with its roles (and pharmacy scope) and linked patients.
CREATE VIEW identity.v_account_personas AS
SELECT a.id            AS account_id,
       a.realm,
       a.display_name,
       CASE a.realm WHEN 'consumer' THEN a.mobile_e164 ELSE a.email::text END AS sign_in_id,
       a.status,
       (SELECT string_agg(ur.role_code || coalesce(' @ ' || ph.name, ''), ', ' ORDER BY ur.role_code)
          FROM identity.user_role ur
          LEFT JOIN pharmacy.pharmacy ph ON ph.id = ur.pharmacy_id
         WHERE ur.user_id = a.id AND ur.revoked_at IS NULL)                     AS roles,
       (SELECT string_agg(p.full_name || ' (' || l.relationship || ')', ', ' ORDER BY l.is_self DESC, p.full_name)
          FROM patient.account_link l
          JOIN patient.patient p ON p.id = l.patient_id
         WHERE l.account_id = a.id AND l.revoked_at IS NULL)                    AS acts_for_patients,
       EXISTS (SELECT 1 FROM identity.credential c
                WHERE c.user_id = a.id AND c.kind = 'totp' AND c.revoked_at IS NULL) AS has_mfa
  FROM identity.user_account a
 WHERE a.deleted_at IS NULL;

-- The authorization question for consumers: which patients may this
-- account see, and what may it do for each?
CREATE VIEW patient.v_account_patient_access AS
SELECT l.account_id,
       a.display_name AS account_name,
       l.patient_id,
       p.uhid,
       p.full_name    AS patient_name,
       l.relationship,
       l.is_self,
       l.scope
  FROM patient.account_link l
  JOIN identity.user_account a ON a.id = l.account_id
  JOIN patient.patient p       ON p.id = l.patient_id
 WHERE l.revoked_at IS NULL
   AND p.deleted_at IS NULL
   AND p.merged_into_id IS NULL;

-- Does this account hold this permission? With p_pharmacy_id, the role
-- must be unscoped or scoped to that pharmacy.
CREATE OR REPLACE FUNCTION identity.has_permission(p_user uuid, p_permission text, p_pharmacy_id uuid DEFAULT NULL)
RETURNS boolean LANGUAGE sql STABLE AS $$
    SELECT EXISTS (
        SELECT 1
          FROM identity.user_role ur
          JOIN identity.role_permission rp ON rp.role_code = ur.role_code
          JOIN identity.user_account a     ON a.id = ur.user_id
         WHERE ur.user_id = p_user
           AND rp.permission_code = p_permission
           AND ur.revoked_at IS NULL
           AND a.status = 'active'
           AND (ur.pharmacy_id IS NULL OR ur.pharmacy_id = p_pharmacy_id))
$$;

-- May this consumer account act on this patient with this scope?
CREATE OR REPLACE FUNCTION patient.can_act_for(p_account uuid, p_patient uuid, p_scope ref.link_scope)
RETURNS boolean LANGUAGE sql STABLE AS $$
    SELECT EXISTS (
        SELECT 1 FROM patient.v_account_patient_access v
         WHERE v.account_id = p_account
           AND v.patient_id = p_patient
           AND p_scope = ANY (v.scope))
$$;

-- Edge case: minors turning 18 within p_days (IST dates). A daily job uses
-- this to end the guardian link and ask the patient for their own consent.
CREATE OR REPLACE FUNCTION patient.minors_turning_18(p_days int DEFAULT 30)
RETURNS TABLE (patient_id uuid, uhid text, full_name text, turns_18_on date, guardian_name text)
LANGUAGE sql STABLE AS $$
    SELECT p.id, p.uhid, p.full_name, g.ends_on, g.guardian_name
      FROM patient.guardian g
      JOIN patient.patient p ON p.id = g.patient_id
     WHERE g.is_active
       AND g.ends_on <= common.today_ist() + p_days
     ORDER BY g.ends_on
$$;
