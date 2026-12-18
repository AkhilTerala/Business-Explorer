-- Fold decomposed Latin accents on both sides of full-text search. Keep Telugu marks.
CREATE FUNCTION eb_search_text(input text) RETURNS text
LANGUAGE sql IMMUTABLE STRICT PARALLEL SAFE
RETURN normalize(regexp_replace(normalize(input, NFD), U&'[\0300-\036F]', '', 'g'), NFC);

ALTER TABLE opportunity ALTER COLUMN search_document SET EXPRESSION AS
  (to_tsvector('simple', eb_search_text(title || ' ' || description)));
