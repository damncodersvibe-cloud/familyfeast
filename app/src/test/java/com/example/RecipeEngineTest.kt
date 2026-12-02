package com.example

import com.example.core.RecipeEngine
import com.example.core.RecipeFilterState
import com.example.data.model.Recipe
import com.example.data.model.RecipeIngredient
import com.example.data.model.RecipeSortOption
import com.example.data.model.RecipeStep
import com.google.firebase.Timestamp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RecipeEngineTest {

    @Test
    fun `servings scaling calculates structured quantities accurately without mutating recipe`() {
        assertEquals(125.0, RecipeEngine.scaleQuantity(250.0, 4.0, 2.0)!!, 0.001)
        assertEquals(500.0, RecipeEngine.scaleQuantity(250.0, 4.0, 8.0)!!, 0.001)
        assertEquals(375.0, RecipeEngine.scaleQuantity(250.0, 4.0, 6.0)!!, 0.001)
        assertNull(RecipeEngine.scaleQuantity(null, 4.0, 8.0))
        assertEquals("½", RecipeEngine.formatCulinaryQuantity(0.5))
        assertEquals("1 ¼", RecipeEngine.formatCulinaryQuantity(1.25))
        assertEquals("3", RecipeEngine.formatCulinaryQuantity(3.0))
    }

    @Test
    fun `shopping aggregation combines identical units and NEVER combines incompatible units`() {
        assertTrue(RecipeEngine.canCombineUnits("g", "G"))
        assertFalse(RecipeEngine.canCombineUnits("g", "pieces"))
        assertFalse(RecipeEngine.canCombineUnits("cup", "ml"))

        val ingredients = listOf(
            RecipeIngredient(id = "1", name = "Tomatoes", quantity = 200.0, unit = "g", prepNote = "diced"),
            RecipeIngredient(id = "2", name = "Tomatoes", quantity = 300.0, unit = "g", prepNote = "pureed"),
            RecipeIngredient(id = "3", name = "Tomatoes", quantity = 2.0, unit = "pieces", prepNote = "whole"),
            RecipeIngredient(id = "4", name = "Salt", quantity = null, unit = "to taste"),
        )

        val result = RecipeEngine.aggregateIngredientsForShopping(ingredients, baseServings = 4.0, targetServings = 8.0)

        // Expect 3 rows: combined grams (1000 g), separate pieces (4 pieces), and unmeasured salt
        assertEquals(3, result.size)
        val gramsRow = result.first { it.unit == "g" }
        val piecesRow = result.first { it.unit == "pieces" }
        val saltRow = result.first { it.name == "Salt" }

        assertEquals(1000.0, gramsRow.quantity!!, 0.01)
        assertEquals(4.0, piecesRow.quantity!!, 0.01)
        assertNull(saltRow.quantity)
    }

    @Test
    fun `combinable search filters and sorting work accurately across real recipe attributes`() {
        val r1 = Recipe(
            id = "r1",
            title = "Masala Dosa",
            cuisine = "Indian",
            mealCategory = "Breakfast",
            prepMinutes = 15,
            cookMinutes = 15,
            totalMinutes = 30,
            difficulty = "Easy",
            dietaryLabels = listOf("Vegan", "Gluten-Free"),
            tags = listOf("crispy", "south-indian"),
            ingredients = listOf(RecipeIngredient(name = "Rice Batter", quantity = 2.0, unit = "cup")),
            contributorName = "Nani",
            favoriteCount = 5,
            status = "published",
            createdAt = Timestamp(1000, 0),
            updatedAt = Timestamp(2000, 0),
        )
        val r2 = Recipe(
            id = "r2",
            title = "Butter Paneer",
            cuisine = "Indian",
            mealCategory = "Dinner",
            prepMinutes = 20,
            cookMinutes = 30,
            totalMinutes = 50,
            difficulty = "Medium",
            dietaryLabels = listOf("Vegetarian"),
            tags = listOf("sunday"),
            ingredients = listOf(RecipeIngredient(name = "Paneer", quantity = 400.0, unit = "g")),
            contributorName = "Mom",
            favoriteCount = 12,
            status = "published",
            createdAt = Timestamp(3000, 0),
            updatedAt = Timestamp(5000, 0),
        )
        val r3 = Recipe(
            id = "r3",
            title = "Avocado Toast",
            cuisine = "American",
            mealCategory = "Breakfast",
            prepMinutes = 5,
            cookMinutes = 5,
            totalMinutes = 10,
            difficulty = "Easy",
            dietaryLabels = listOf("Vegan"),
            tags = listOf("quick"),
            ingredients = listOf(RecipeIngredient(name = "Avocado", quantity = 1.0, unit = "pieces")),
            contributorName = "Mom",
            favoriteCount = 2,
            status = "draft",
            createdAt = Timestamp(4000, 0),
            updatedAt = Timestamp(4000, 0),
        )
        val all = listOf(r1, r2, r3)

        // Multi-facet filter: Breakfast + Vegan + maxPrep <= 15
        val breakfastVegan = RecipeEngine.filterAndSortRecipes(
            recipes = all,
            favoriteRecipeIds = setOf("r1"),
            collectionRecipeIds = null,
            filter = RecipeFilterState(mealCategory = "Breakfast", dietaryLabel = "Vegan", maxPrepMinutes = 15),
        )
        assertEquals(listOf("r3", "r1"), breakfastVegan.map { it.id })

        // Favourites only + ingredient filter
        val favRice = RecipeEngine.filterAndSortRecipes(
            recipes = all,
            favoriteRecipeIds = setOf("r1", "r2"),
            collectionRecipeIds = null,
            filter = RecipeFilterState(favoritesOnly = true, ingredientQuery = "rice"),
        )
        assertEquals(listOf("r1"), favRice.map { it.id })

        // Sort checks: Alphabetical, Oldest, Most Favourited, Recently Updated
        assertEquals(
            listOf("r3", "r2", "r1"),
            RecipeEngine.filterAndSortRecipes(all, emptySet(), null, RecipeFilterState(sortOption = RecipeSortOption.ALPHABETICAL)).map { it.id }
        )
        assertEquals(
            listOf("r1", "r2", "r3"),
            RecipeEngine.filterAndSortRecipes(all, emptySet(), null, RecipeFilterState(sortOption = RecipeSortOption.OLDEST)).map { it.id }
        )
        assertEquals(
            listOf("r2", "r1", "r3"),
            RecipeEngine.filterAndSortRecipes(all, emptySet(), null, RecipeFilterState(sortOption = RecipeSortOption.MOST_FAVOURITED)).map { it.id }
        )
        assertEquals(
            listOf("r2", "r3", "r1"),
            RecipeEngine.filterAndSortRecipes(all, emptySet(), null, RecipeFilterState(sortOption = RecipeSortOption.RECENTLY_UPDATED)).map { it.id }
        )
    }

    @Test
    fun `version history diff detection identifies ingredient, quantity, step, photo, and description changes`() {
        val base = Recipe(
            id = "rec_1",
            title = "Dal Tadka",
            shortDescription = "Comforting yellow lentils",
            ingredients = listOf(RecipeIngredient(id = "i1", name = "Toor Dal", quantity = 200.0, unit = "g")),
            steps = listOf(RecipeStep(id = "s1", stepNumber = 1, instruction = "Rinse and boil lentils.")),
            coverImageData = "data:image/jpeg;base64,AAA",
        )

        // Initial version
        val (initSections, initSummary) = RecipeEngine.detectVersionChanges(null, base)
        assertEquals(listOf("Initial Version"), initSections)
        assertTrue(initSummary.contains("Created initial"))

        // Quantity + Instructions + Photo change
        val edited = base.copy(
            shortDescription = "Smoky restaurant-style yellow lentils",
            ingredients = listOf(RecipeIngredient(id = "i1", name = "Toor Dal", quantity = 300.0, unit = "g")),
            steps = listOf(
                RecipeStep(id = "s1", stepNumber = 1, instruction = "Rinse and pressure cook lentils."),
                RecipeStep(id = "s2", stepNumber = 2, instruction = "Pour hot ghee tadka over dal."),
            ),
            coverImageData = "data:image/jpeg;base64,BBB",
        )
        val (sections, summary) = RecipeEngine.detectVersionChanges(base, edited, photosChanged = true)
        assertTrue("Description" in sections)
        assertTrue("Quantities" in sections)
        assertTrue("Instructions" in sections)
        assertTrue("Photographs" in sections)
        assertTrue(summary.startsWith("Updated "))
    }
}
