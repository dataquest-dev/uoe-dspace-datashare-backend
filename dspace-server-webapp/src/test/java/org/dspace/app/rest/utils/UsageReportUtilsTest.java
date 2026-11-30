/**
 * The contents of this file are subject to the license and copyright
 * detailed in the LICENSE and NOTICE files at the root of the source
 * tree and available online at
 *
 * http://www.dspace.org/license/
 */
package org.dspace.app.rest.utils;

import static org.junit.Assert.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

import org.dspace.app.rest.model.UsageReportPointRest;
import org.dspace.app.rest.model.UsageReportRest;
import org.dspace.authorize.service.AuthorizeService;
import org.dspace.content.Item;
import org.dspace.content.service.ItemService;
import org.dspace.core.Constants;
import org.dspace.core.Context;
import org.dspace.statistics.Dataset;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.MockitoJUnitRunner;
import org.springframework.data.domain.PageRequest;

/**
 * Unit tests for the paging of the repository-wide TotalVisits report in {@link UsageReportUtils}.
 */
@RunWith(MockitoJUnitRunner.class)
public class UsageReportUtilsTest {

    @InjectMocks
    private UsageReportUtils usageReportUtils;

    @Mock
    private ItemService itemService;

    @Mock
    private AuthorizeService authorizeService;

    @Mock
    private Context context;

    @Test
    public void createItemVisitsPage_LooksUpOnlyTheItemsOfThePage() throws Exception {
        Dataset itemVisits = createRanking(5);

        UsageReportRest report = usageReportUtils.createItemVisitsPage(context, itemVisits, PageRequest.of(1, 2));

        verify(itemService).findByIdOrLegacyId(context, "item-2");
        verify(itemService).findByIdOrLegacyId(context, "item-3");
        verifyNoMoreInteractions(itemService);
        assertEquals(List.of("item-2", "item-3"), getPointIds(report));
        assertEquals(List.of(3, 2), getPointViews(report));
        assertEquals(5, report.getPointsPage().getTotalElements());
        assertEquals(3, report.getPointsPage().getTotalPages());
        assertEquals(1, report.getPointsPage().getNumber());
        assertEquals(2, report.getPointsPage().getSize());
    }

    @Test
    public void createItemVisitsPage_NamesReadableItemsByUuidAndTitle() throws Exception {
        Dataset itemVisits = createRanking(1);
        UUID itemUuid = UUID.randomUUID();
        Item item = mockItem(itemUuid);
        when(item.getName()).thenReturn("Dataset title");
        when(authorizeService.authorizeActionBoolean(context, item, Constants.READ)).thenReturn(true);

        UsageReportRest report = usageReportUtils.createItemVisitsPage(context, itemVisits, PageRequest.of(0, 10));

        UsageReportPointRest point = report.getPoints().get(0);
        assertEquals(itemUuid.toString(), point.getId());
        assertEquals("Dataset title", point.getLabel());
        assertEquals("item", point.getType());
    }

    @Test
    public void createItemVisitsPage_HidesTitleOfItemsTheUserMayNotRead() throws Exception {
        Dataset itemVisits = createRanking(1);
        UUID itemUuid = UUID.randomUUID();
        Item item = mockItem(itemUuid);
        when(authorizeService.authorizeActionBoolean(context, item, Constants.READ)).thenReturn(false);

        UsageReportRest report = usageReportUtils.createItemVisitsPage(context, itemVisits, PageRequest.of(0, 10));

        UsageReportPointRest point = report.getPoints().get(0);
        assertEquals(itemUuid.toString(), point.getId());
        assertEquals("item-0", point.getLabel());
    }

    @Test
    public void createItemVisitsPage_PagePastTheEnd_IsEmpty() throws Exception {
        Dataset itemVisits = createRanking(3);

        UsageReportRest report = usageReportUtils.createItemVisitsPage(context, itemVisits,
                                                                       PageRequest.of(Integer.MAX_VALUE, 100));

        verifyNoMoreInteractions(itemService);
        assertEquals(List.of(), report.getPoints());
        assertEquals(3, report.getPointsPage().getTotalElements());
    }

    /**
     * Create a ranking of item ids "item-0" to "item-(n-1)" with n down to 1 views, as Solr returns it.
     */
    private Dataset createRanking(int numberOfItems) {
        Dataset dataset = new Dataset(1, numberOfItems);
        for (int i = 0; i < numberOfItems; i++) {
            dataset.setColLabel(i, "item-" + i);
            dataset.addValueToMatrix(0, i, numberOfItems - i);
        }
        return dataset;
    }

    private Item mockItem(UUID uuid) throws Exception {
        Item item = mock(Item.class);
        when(item.getID()).thenReturn(uuid);
        when(itemService.findByIdOrLegacyId(context, "item-0")).thenReturn(item);
        return item;
    }

    private List<String> getPointIds(UsageReportRest report) {
        return report.getPoints().stream().map(UsageReportPointRest::getId).collect(Collectors.toList());
    }

    private List<Integer> getPointViews(UsageReportRest report) {
        return report.getPoints().stream().map(point -> point.getValues().get("views")).collect(Collectors.toList());
    }
}
