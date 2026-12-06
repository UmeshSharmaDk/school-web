package com.schoolweb.app

import org.junit.Assert.assertEquals
import org.junit.Test

class EnrollTest {
    private val rows = listOf(
        Row("Class 1", "General", 10, 8),
        Row("Class 1", "SC", 3, 2),
        Row("Class 2", "General", 7, 9),
        Row("Class 2", "SC", 1, 4),
    )

    @Test fun allRowsGroupByClassInOrder() {
        assertEquals(listOf(Group("Class 1", 13, 10), Group("Class 2", 8, 13)), groupEnrollments(rows, "", ""))
    }

    @Test fun categoryFilterKeepsClassGroups() {
        assertEquals(listOf(Group("Class 1", 3, 2), Group("Class 2", 1, 4)), groupEnrollments(rows, "SC", ""))
    }

    @Test fun classOnlyGroupsByCategory() {
        assertEquals(listOf(Group("General", 7, 9), Group("SC", 1, 4)), groupEnrollments(rows, "", "Class 2"))
    }

    @Test fun bothFiltersGiveOneGroup() {
        assertEquals(listOf(Group("Class 1", 10, 8)), groupEnrollments(rows, "General", "Class 1"))
    }

    @Test fun serverAddressIsNormalised() {
        assertEquals("http://192.168.1.5:3000/", Store.normalize(" 192.168.1.5:3000 "))
        assertEquals("https://school.in/", Store.normalize("https://school.in///"))
    }
}
