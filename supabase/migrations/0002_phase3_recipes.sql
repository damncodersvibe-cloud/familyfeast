-- =============================================================================
-- FAMILY FEAST — PHASE 3 POSTGRESQL / SUPABASE MIGRATION (RECIPE MANAGEMENT)
-- Tables: recipes, recipe_ingredients, recipe_steps, recipe_media, recipe_tags,
--         recipe_favorites, recipe_collections, collection_recipes, recipe_versions,
--         plus private Supabase Storage bucket & RLS policies.
-- Non-destructive: Preserves all Phase 2 tables, constraints, and policies.
-- =============================================================================

-- -----------------------------------------------------------------------------
-- 1. RECIPES
-- -----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS public.recipes (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  family_id UUID NOT NULL REFERENCES public.families(id) ON DELETE CASCADE,
  created_by UUID NOT NULL REFERENCES public.profiles(id) ON DELETE RESTRICT,
  updated_by UUID NOT NULL REFERENCES public.profiles(id) ON DELETE RESTRICT,
  title TEXT NOT NULL CHECK (char_length(trim(title)) BETWEEN 2 AND 120),
  short_description TEXT NOT NULL DEFAULT '' CHECK (char_length(short_description) <= 400),
  cuisine TEXT NOT NULL DEFAULT '' CHECK (char_length(cuisine) <= 60),
  meal_category TEXT NOT NULL DEFAULT 'Dinner' CHECK (char_length(meal_category) <= 60),
  prep_minutes INT NOT NULL DEFAULT 0 CHECK (prep_minutes >= 0 AND prep_minutes <= 2880),
  cook_minutes INT NOT NULL DEFAULT 0 CHECK (cook_minutes >= 0 AND cook_minutes <= 2880),
  total_minutes INT GENERATED ALWAYS AS (prep_minutes + cook_minutes) STORED,
  servings NUMERIC(6, 2) NOT NULL DEFAULT 4 CHECK (servings > 0 AND servings <= 100),
  difficulty TEXT NOT NULL DEFAULT 'Medium' CHECK (difficulty IN ('Easy', 'Medium', 'Hard')),
  dietary_labels TEXT[] NOT NULL DEFAULT '{}' CHECK (coalesce(array_length(dietary_labels, 1), 0) <= 15),
  contributor_name TEXT NOT NULL DEFAULT '' CHECK (char_length(contributor_name) <= 80),
  family_story TEXT NOT NULL DEFAULT '' CHECK (char_length(family_story) <= 2000),
  source_info TEXT NOT NULL DEFAULT '' CHECK (char_length(source_info) <= 300),
  status TEXT NOT NULL DEFAULT 'draft' CHECK (status IN ('draft', 'published')),
  current_version INT NOT NULL DEFAULT 1 CHECK (current_version >= 1),
  favorite_count INT NOT NULL DEFAULT 0 CHECK (favorite_count >= 0),
  search_vector TSVECTOR GENERATED ALWAYS AS (
    setweight(to_tsvector('english', coalesce(title, '')), 'A') ||
    setweight(to_tsvector('english', coalesce(short_description, '') || ' ' || coalesce(cuisine, '') || ' ' || coalesce(meal_category, '')), 'B') ||
    setweight(to_tsvector('english', coalesce(contributor_name, '') || ' ' || coalesce(family_story, '')), 'C')
  ) STORED,
  created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
  updated_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX IF NOT EXISTS idx_recipes_family_status_updated
  ON public.recipes(family_id, status, updated_at DESC);
CREATE INDEX IF NOT EXISTS idx_recipes_family_category
  ON public.recipes(family_id, meal_category);
CREATE INDEX IF NOT EXISTS idx_recipes_family_cuisine
  ON public.recipes(family_id, cuisine);
CREATE INDEX IF NOT EXISTS idx_recipes_family_favorites
  ON public.recipes(family_id, favorite_count DESC);
CREATE INDEX IF NOT EXISTS idx_recipes_search_vector
  ON public.recipes USING GIN (search_vector);
CREATE INDEX IF NOT EXISTS idx_recipes_dietary_labels
  ON public.recipes USING GIN (dietary_labels);

-- Prevent any user from moving a recipe to a different family workspace
CREATE OR REPLACE FUNCTION public.prevent_family_id_change()
RETURNS TRIGGER
LANGUAGE plpgsql
AS $$
BEGIN
  IF NEW.family_id <> OLD.family_id THEN
    RAISE EXCEPTION 'Workspace family_id is immutable and cannot be changed';
  END IF;
  RETURN NEW;
END;
$$;

DROP TRIGGER IF EXISTS trg_recipes_immutable_family ON public.recipes;
CREATE TRIGGER trg_recipes_immutable_family
  BEFORE UPDATE ON public.recipes
  FOR EACH ROW EXECUTE FUNCTION public.prevent_family_id_change();

-- -----------------------------------------------------------------------------
-- 2. RECIPE INGREDIENTS (STRUCTURED QUANTITIES & UNITS)
-- -----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS public.recipe_ingredients (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  recipe_id UUID NOT NULL REFERENCES public.recipes(id) ON DELETE CASCADE,
  family_id UUID NOT NULL REFERENCES public.families(id) ON DELETE CASCADE,
  group_name TEXT NOT NULL DEFAULT 'Main' CHECK (char_length(group_name) <= 60),
  name TEXT NOT NULL CHECK (char_length(trim(name)) BETWEEN 1 AND 120),
  quantity NUMERIC(10, 3) NULL CHECK (quantity IS NULL OR quantity > 0),
  unit TEXT NOT NULL DEFAULT '' CHECK (
    unit IN ('', 'g', 'kg', 'ml', 'l', 'tsp', 'tbsp', 'cup', 'pieces', 'pinch', 'cloves', 'slices', 'bunch', 'to taste')
  ),
  prep_note TEXT NOT NULL DEFAULT '' CHECK (char_length(prep_note) <= 160),
  is_optional BOOLEAN NOT NULL DEFAULT FALSE,
  sort_order INT NOT NULL DEFAULT 0 CHECK (sort_order >= 0),
  created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX IF NOT EXISTS idx_recipe_ingredients_recipe_order
  ON public.recipe_ingredients(recipe_id, sort_order);
CREATE INDEX IF NOT EXISTS idx_recipe_ingredients_family_name
  ON public.recipe_ingredients(family_id, lower(name));

-- -----------------------------------------------------------------------------
-- 3. RECIPE STEPS
-- -----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS public.recipe_steps (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  recipe_id UUID NOT NULL REFERENCES public.recipes(id) ON DELETE CASCADE,
  family_id UUID NOT NULL REFERENCES public.families(id) ON DELETE CASCADE,
  step_number INT NOT NULL CHECK (step_number >= 1),
  instruction TEXT NOT NULL CHECK (char_length(trim(instruction)) BETWEEN 1 AND 2000),
  duration_minutes INT NULL CHECK (duration_minutes IS NULL OR (duration_minutes >= 0 AND duration_minutes <= 1440)),
  cooking_note TEXT NOT NULL DEFAULT '' CHECK (char_length(cooking_note) <= 400),
  photo_media_id UUID NULL,
  created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
  UNIQUE (recipe_id, step_number)
);

CREATE INDEX IF NOT EXISTS idx_recipe_steps_recipe_number
  ON public.recipe_steps(recipe_id, step_number);

-- -----------------------------------------------------------------------------
-- 4. RECIPE MEDIA (PRIVATE STORAGE REFERENCES)
-- -----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS public.recipe_media (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  recipe_id UUID NOT NULL REFERENCES public.recipes(id) ON DELETE CASCADE,
  family_id UUID NOT NULL REFERENCES public.families(id) ON DELETE CASCADE,
  uploaded_by UUID NOT NULL REFERENCES public.profiles(id) ON DELETE RESTRICT,
  media_role TEXT NOT NULL DEFAULT 'additional' CHECK (media_role IN ('main', 'additional', 'step')),
  storage_path TEXT NOT NULL CHECK (char_length(storage_path) BETWEEN 5 AND 500),
  mime_type TEXT NOT NULL CHECK (mime_type IN ('image/jpeg', 'image/png', 'image/webp')),
  size_bytes INT NOT NULL CHECK (size_bytes > 0 AND size_bytes <= 10485760),
  caption TEXT NOT NULL DEFAULT '' CHECK (char_length(caption) <= 200),
  sort_order INT NOT NULL DEFAULT 0 CHECK (sort_order >= 0),
  created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX IF NOT EXISTS idx_recipe_media_recipe_role
  ON public.recipe_media(recipe_id, media_role, sort_order);

-- -----------------------------------------------------------------------------
-- 5. RECIPE TAGS
-- -----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS public.recipe_tags (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  recipe_id UUID NOT NULL REFERENCES public.recipes(id) ON DELETE CASCADE,
  family_id UUID NOT NULL REFERENCES public.families(id) ON DELETE CASCADE,
  tag TEXT NOT NULL CHECK (char_length(trim(tag)) BETWEEN 1 AND 40),
  created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
  UNIQUE (recipe_id, tag)
);

CREATE INDEX IF NOT EXISTS idx_recipe_tags_family_tag
  ON public.recipe_tags(family_id, lower(tag));

-- -----------------------------------------------------------------------------
-- 6. RECIPE FAVORITES (PER-USER WITHIN FAMILY)
-- -----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS public.recipe_favorites (
  recipe_id UUID NOT NULL REFERENCES public.recipes(id) ON DELETE CASCADE,
  user_id UUID NOT NULL REFERENCES public.profiles(id) ON DELETE CASCADE,
  family_id UUID NOT NULL REFERENCES public.families(id) ON DELETE CASCADE,
  created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
  PRIMARY KEY (recipe_id, user_id)
);

CREATE INDEX IF NOT EXISTS idx_recipe_favorites_user_family
  ON public.recipe_favorites(user_id, family_id, created_at DESC);

-- -----------------------------------------------------------------------------
-- 7. RECIPE COLLECTIONS & COLLECTION_RECIPES
-- -----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS public.recipe_collections (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  family_id UUID NOT NULL REFERENCES public.families(id) ON DELETE CASCADE,
  created_by UUID NOT NULL REFERENCES public.profiles(id) ON DELETE RESTRICT,
  name TEXT NOT NULL CHECK (char_length(trim(name)) BETWEEN 2 AND 60),
  description TEXT NOT NULL DEFAULT '' CHECK (char_length(description) <= 240),
  emoji TEXT NOT NULL DEFAULT '📚' CHECK (char_length(emoji) BETWEEN 1 AND 16),
  accent_color TEXT NOT NULL DEFAULT '#8B5CF6' CHECK (char_length(accent_color) BETWEEN 4 AND 16),
  created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
  updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
  UNIQUE (family_id, name)
);

CREATE INDEX IF NOT EXISTS idx_recipe_collections_family
  ON public.recipe_collections(family_id, name);

DROP TRIGGER IF EXISTS trg_collections_immutable_family ON public.recipe_collections;
CREATE TRIGGER trg_collections_immutable_family
  BEFORE UPDATE ON public.recipe_collections
  FOR EACH ROW EXECUTE FUNCTION public.prevent_family_id_change();

CREATE TABLE IF NOT EXISTS public.collection_recipes (
  collection_id UUID NOT NULL REFERENCES public.recipe_collections(id) ON DELETE CASCADE,
  recipe_id UUID NOT NULL REFERENCES public.recipes(id) ON DELETE CASCADE,
  family_id UUID NOT NULL REFERENCES public.families(id) ON DELETE CASCADE,
  sort_order INT NOT NULL DEFAULT 0 CHECK (sort_order >= 0),
  added_by UUID NOT NULL REFERENCES public.profiles(id) ON DELETE RESTRICT,
  added_at TIMESTAMPTZ NOT NULL DEFAULT now(),
  PRIMARY KEY (collection_id, recipe_id)
);

CREATE INDEX IF NOT EXISTS idx_collection_recipes_order
  ON public.collection_recipes(collection_id, sort_order);

-- -----------------------------------------------------------------------------
-- 8. RECIPE VERSIONS (IMMUTABLE SNAPSHOT HISTORY)
-- -----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS public.recipe_versions (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  recipe_id UUID NOT NULL REFERENCES public.recipes(id) ON DELETE CASCADE,
  family_id UUID NOT NULL REFERENCES public.families(id) ON DELETE CASCADE,
  version_number INT NOT NULL CHECK (version_number >= 1),
  edited_by UUID NOT NULL REFERENCES public.profiles(id) ON DELETE RESTRICT,
  editor_name TEXT NOT NULL CHECK (char_length(editor_name) BETWEEN 1 AND 80),
  change_summary TEXT NOT NULL CHECK (char_length(change_summary) BETWEEN 2 AND 300),
  changed_sections TEXT[] NOT NULL DEFAULT '{}',
  snapshot_json JSONB NOT NULL,
  created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
  UNIQUE (recipe_id, version_number)
);

CREATE INDEX IF NOT EXISTS idx_recipe_versions_recipe_desc
  ON public.recipe_versions(recipe_id, version_number DESC);

-- -----------------------------------------------------------------------------
-- 9. STRICT ROW LEVEL SECURITY (RLS) FOR ALL PHASE 3 TABLES
-- -----------------------------------------------------------------------------
ALTER TABLE public.recipes ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.recipes FORCE ROW LEVEL SECURITY;
ALTER TABLE public.recipe_ingredients ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.recipe_ingredients FORCE ROW LEVEL SECURITY;
ALTER TABLE public.recipe_steps ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.recipe_steps FORCE ROW LEVEL SECURITY;
ALTER TABLE public.recipe_media ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.recipe_media FORCE ROW LEVEL SECURITY;
ALTER TABLE public.recipe_tags ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.recipe_tags FORCE ROW LEVEL SECURITY;
ALTER TABLE public.recipe_favorites ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.recipe_favorites FORCE ROW LEVEL SECURITY;
ALTER TABLE public.recipe_collections ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.recipe_collections FORCE ROW LEVEL SECURITY;
ALTER TABLE public.collection_recipes ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.collection_recipes FORCE ROW LEVEL SECURITY;
ALTER TABLE public.recipe_versions ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.recipe_versions FORCE ROW LEVEL SECURITY;

-- Recipes: Viewers see published only; Owners & Editors see all workspace recipes
CREATE POLICY "recipes_select_family_scoped" ON public.recipes
  FOR SELECT USING (
    public.is_family_member(family_id)
    AND (
      status = 'published'
      OR public.has_family_role(family_id, ARRAY['owner', 'editor'])
    )
  );

CREATE POLICY "recipes_insert_owner_editor" ON public.recipes
  FOR INSERT WITH CHECK (
    created_by = auth.uid()
    AND updated_by = auth.uid()
    AND public.has_family_role(family_id, ARRAY['owner', 'editor'])
  );

CREATE POLICY "recipes_update_owner_editor" ON public.recipes
  FOR UPDATE USING (
    public.has_family_role(family_id, ARRAY['owner', 'editor'])
  )
  WITH CHECK (
    updated_by = auth.uid()
    AND public.has_family_role(family_id, ARRAY['owner', 'editor'])
  );

CREATE POLICY "recipes_delete_owner_or_creator_editor" ON public.recipes
  FOR DELETE USING (
    public.has_family_role(family_id, ARRAY['owner'])
    OR (created_by = auth.uid() AND public.has_family_role(family_id, ARRAY['editor']))
  );

-- Recipe Ingredients, Steps, Tags: inherit family membership & editor/owner write rules
CREATE POLICY "recipe_ingredients_select" ON public.recipe_ingredients
  FOR SELECT USING (public.is_family_member(family_id));
CREATE POLICY "recipe_ingredients_write" ON public.recipe_ingredients
  FOR ALL USING (public.has_family_role(family_id, ARRAY['owner', 'editor']))
  WITH CHECK (public.has_family_role(family_id, ARRAY['owner', 'editor']));

CREATE POLICY "recipe_steps_select" ON public.recipe_steps
  FOR SELECT USING (public.is_family_member(family_id));
CREATE POLICY "recipe_steps_write" ON public.recipe_steps
  FOR ALL USING (public.has_family_role(family_id, ARRAY['owner', 'editor']))
  WITH CHECK (public.has_family_role(family_id, ARRAY['owner', 'editor']));

CREATE POLICY "recipe_tags_select" ON public.recipe_tags
  FOR SELECT USING (public.is_family_member(family_id));
CREATE POLICY "recipe_tags_write" ON public.recipe_tags
  FOR ALL USING (public.has_family_role(family_id, ARRAY['owner', 'editor']))
  WITH CHECK (public.has_family_role(family_id, ARRAY['owner', 'editor']));

-- Recipe Media: family members read; only owner/editor upload or delete
CREATE POLICY "recipe_media_select" ON public.recipe_media
  FOR SELECT USING (public.is_family_member(family_id));
CREATE POLICY "recipe_media_insert" ON public.recipe_media
  FOR INSERT WITH CHECK (
    uploaded_by = auth.uid()
    AND public.has_family_role(family_id, ARRAY['owner', 'editor'])
  );
CREATE POLICY "recipe_media_delete" ON public.recipe_media
  FOR DELETE USING (public.has_family_role(family_id, ARRAY['owner', 'editor']));

-- Recipe Favorites: members read; strictly self-scoped toggle inside active family
CREATE POLICY "recipe_favorites_select" ON public.recipe_favorites
  FOR SELECT USING (public.is_family_member(family_id));
CREATE POLICY "recipe_favorites_insert_self" ON public.recipe_favorites
  FOR INSERT WITH CHECK (
    user_id = auth.uid() AND public.is_family_member(family_id)
  );
CREATE POLICY "recipe_favorites_delete_self" ON public.recipe_favorites
  FOR DELETE USING (
    user_id = auth.uid() AND public.is_family_member(family_id)
  );

-- Collections & Collection Recipes: members view; owner/editor manage
CREATE POLICY "recipe_collections_select" ON public.recipe_collections
  FOR SELECT USING (public.is_family_member(family_id));
CREATE POLICY "recipe_collections_write" ON public.recipe_collections
  FOR ALL USING (public.has_family_role(family_id, ARRAY['owner', 'editor']))
  WITH CHECK (public.has_family_role(family_id, ARRAY['owner', 'editor']));

CREATE POLICY "collection_recipes_select" ON public.collection_recipes
  FOR SELECT USING (public.is_family_member(family_id));
CREATE POLICY "collection_recipes_write" ON public.collection_recipes
  FOR ALL USING (public.has_family_role(family_id, ARRAY['owner', 'editor']))
  WITH CHECK (public.has_family_role(family_id, ARRAY['owner', 'editor']));

-- Recipe Versions: strictly immutable history (no UPDATE or DELETE policies)
CREATE POLICY "recipe_versions_select" ON public.recipe_versions
  FOR SELECT USING (public.is_family_member(family_id));
CREATE POLICY "recipe_versions_insert_owner_editor" ON public.recipe_versions
  FOR INSERT WITH CHECK (
    edited_by = auth.uid()
    AND public.has_family_role(family_id, ARRAY['owner', 'editor'])
  );

-- -----------------------------------------------------------------------------
-- 10. DEDICATED PRIVATE SUPABASE STORAGE BUCKET & OBJECT RLS POLICIES
-- -----------------------------------------------------------------------------
INSERT INTO storage.buckets (id, name, public, file_size_limit, allowed_mime_types)
VALUES (
  'family-feast-media',
  'family-feast-media',
  FALSE,
  10485760,
  ARRAY['image/jpeg', 'image/png', 'image/webp']
)
ON CONFLICT (id) DO NOTHING;

-- Path format: families/<family_id>/recipes/<recipe_id>/<media_id>.webp
CREATE POLICY "family_media_read" ON storage.objects
  FOR SELECT USING (
    bucket_id = 'family-feast-media'
    AND (storage.foldername(name))[1] = 'families'
    AND public.is_family_member(((storage.foldername(name))[2])::UUID)
  );

CREATE POLICY "family_media_upload" ON storage.objects
  FOR INSERT WITH CHECK (
    bucket_id = 'family-feast-media'
    AND (storage.foldername(name))[1] = 'families'
    AND public.has_family_role(((storage.foldername(name))[2])::UUID, ARRAY['owner', 'editor'])
  );

CREATE POLICY "family_media_delete" ON storage.objects
  FOR DELETE USING (
    bucket_id = 'family-feast-media'
    AND (storage.foldername(name))[1] = 'families'
    AND public.has_family_role(((storage.foldername(name))[2])::UUID, ARRAY['owner', 'editor'])
  );
