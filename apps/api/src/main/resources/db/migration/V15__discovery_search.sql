-- Build an AND query from normalized lexemes, never from raw tsquery syntax.
-- One-character terms stay exact. Punctuation alone yields NULL (no matches).
CREATE FUNCTION eb_prefix_query(input text) RETURNS tsquery
LANGUAGE sql IMMUTABLE STRICT PARALLEL SAFE AS $$
  SELECT string_agg(quote_literal(word) ||
      CASE WHEN char_length(word) >= 2 THEN ':*' ELSE '' END, ' & ')::tsquery
  FROM unnest(tsvector_to_array(to_tsvector('simple', eb_search_text(input)))) AS words(word)
$$;

-- Keep search-only fields out of the public projection and publication snapshots.
CREATE VIEW discovery_listing AS
SELECT p.*,
       to_tsvector('simple', eb_search_text(p.title)) AS title_terms,
       to_tsvector('simple', eb_search_text(concat_ws(' ', p.business_name, p.sector,
           array_to_string(p.skills, ' '), p.role, p.name_en, p.name_te))) AS other_terms
FROM public_listing p;
