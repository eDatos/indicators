package es.gobcan.istac.indicators.web.client.widgets;

import static es.gobcan.istac.indicators.web.client.IndicatorsWeb.getConstants;

import java.util.List;

import org.siemac.metamac.core.common.criteria.shared.MetamacCriteriaOrder.OrderTypeEnum;
import org.siemac.metamac.core.common.dto.ExternalItemDto;
import org.siemac.metamac.core.common.util.shared.StringUtils;
import org.siemac.metamac.web.common.client.MetamacWebCommon;
import org.siemac.metamac.web.common.client.utils.FormItemUtils;
import org.siemac.metamac.web.common.client.widgets.BaseAdvancedSearchSectionStack;
import org.siemac.metamac.web.common.client.widgets.form.GroupDynamicForm;
import org.siemac.metamac.web.common.client.widgets.form.fields.CustomButtonItem;
import org.siemac.metamac.web.common.client.widgets.form.fields.I18nSelectItem;

import com.smartgwt.client.widgets.form.DynamicForm;
import com.smartgwt.client.widgets.form.FormItemIfFunction;
import com.smartgwt.client.widgets.form.fields.FormItem;
import com.smartgwt.client.widgets.form.fields.SelectItem;
import com.smartgwt.client.widgets.form.fields.TextItem;
import com.smartgwt.client.widgets.form.fields.events.ClickEvent;
import com.smartgwt.client.widgets.form.fields.events.ClickHandler;

import es.gobcan.istac.indicators.core.criteria.IndicatorCriteriaOrderEnum;
import es.gobcan.istac.indicators.core.enume.domain.IndicatorProcStatusEnum;
import es.gobcan.istac.indicators.web.client.indicator.presenter.IndicatorListUiHandler;
import es.gobcan.istac.indicators.web.client.model.ds.IndicatorDS;
import es.gobcan.istac.indicators.web.client.utils.ClientCriteriaUtils;
import es.gobcan.istac.indicators.web.client.utils.CommonUtils;
import es.gobcan.istac.indicators.web.shared.criteria.IndicatorCriteria;

public class IndicatorsSearchSectionStack extends BaseAdvancedSearchSectionStack {

    private static final IndicatorCriteriaOrderEnum[] ORDER_BY_CRITERIA = new IndicatorCriteriaOrderEnum[]{IndicatorCriteriaOrderEnum.CODE, IndicatorCriteriaOrderEnum.TITLE,
            IndicatorCriteriaOrderEnum.PRODUCTION_PROC_STATUS, IndicatorCriteriaOrderEnum.DIFFUSION_PROC_STATUS};

    private IndicatorListUiHandler    uiHandlers;

    private CategoryElementSelectItem categoryElementSelectItem;

    public IndicatorsSearchSectionStack() {
    }

    @Override
    protected void createAdvancedSearchForm() {
        advancedSearchForm = new GroupDynamicForm(StringUtils.EMPTY);
        advancedSearchForm.setPadding(5);
        advancedSearchForm.setMargin(5);
        advancedSearchForm.setVisible(false);

        TextItem title = new TextItem(IndicatorDS.TITLE, getConstants().indicDetailTitle());
        categoryElementSelectItem = new CategoryElementSelectItem(advancedSearchForm, true, null);
        I18nSelectItem productionVersionProcStatus = new I18nSelectItem(IndicatorDS.PROC_STATUS, getConstants().indicatorProductionEnvironmentProcStatus(), IndicatorProcStatusEnum.values(), CommonUtils.INDICATOR_PROC_STATUS_ENUM_PREFIX, false);
        productionVersionProcStatus.setAllowEmptyValue(true);
        I18nSelectItem diffusionVersionProcStatus = new I18nSelectItem(IndicatorDS.PROC_STATUS_DIFF, getConstants().indicatorDiffusionEnvironmentProcStatus(), IndicatorProcStatusEnum.values(), CommonUtils.INDICATOR_PROC_STATUS_ENUM_PREFIX, false);
        diffusionVersionProcStatus.setAllowEmptyValue(true);

        I18nSelectItem orderBy = new I18nSelectItem(IndicatorDS.ORDER_BY, getConstants().orderBy(), ORDER_BY_CRITERIA, CommonUtils.INDICATOR_CRITERIA_ORDER_ENUM_PREFIX, false);
        orderBy.setAllowEmptyValue(true);
        orderBy.setStartRow(true);
        orderBy.setWidth(200);
        orderBy.addChangedHandler(FormItemUtils.getMarkForRedrawChangedHandler(advancedSearchForm));

        I18nSelectItem orderType = new I18nSelectItem(IndicatorDS.ORDER_TYPE, getConstants().orderType(), CommonUtils.getOrderTypeValues(), CommonUtils.ORDER_TYPE_ENUM_PREFIX, false);
        orderType.setDefaultValue(OrderTypeEnum.ASC.name());
        orderType.setShowIfCondition(new FormItemIfFunction() {

            @Override
            public boolean execute(FormItem item, Object value, DynamicForm form) {
                return !StringUtils.isBlank(form.getValueAsString(IndicatorDS.ORDER_BY));
            }
        });

        CustomButtonItem searchItem = new CustomButtonItem(ADVANCED_SEARCH_ITEM_NAME, MetamacWebCommon.getConstants().search());
        searchItem.setColSpan(4);
        searchItem.addClickHandler(new ClickHandler() {

            @Override
            public void onClick(ClickEvent event) {
                retrieveResources();
            }
        });

        SelectItem notifyPopulationErrors = new SelectItem(IndicatorDS.NOTIFY_POPULATION_ERRORS, getConstants().indicDetailNotifyPopulationErrors());
        notifyPopulationErrors.setValueMap(CommonUtils.getIndicatorNotifyPopulationErrorsValueMap());
        notifyPopulationErrors.setWidth(200);

        SelectItem mainIndicator = new SelectItem(IndicatorDS.MAIN_INDICATOR, getConstants().indicatorMain());
        mainIndicator.setValueMap(CommonUtils.getYesOrNoValueMap());

        FormItem[] advancedSearchFormItems = new FormItem[]{title, categoryElementSelectItem.getItem(), productionVersionProcStatus, diffusionVersionProcStatus, notifyPopulationErrors, mainIndicator,
                orderBy,
                orderType, searchItem};
        setFormItemsInAdvancedSearchForm(advancedSearchFormItems);
    }

    @Override
    protected void retrieveResources() {
        getUiHandlers().retrieveIndicators(getIndicatorCriteria());
    }

    @Override
    protected void showAdvancedSearchSection() {
        super.showAdvancedSearchSection();
    }

    public IndicatorCriteria getIndicatorCriteria() {
        IndicatorCriteria criteria = new IndicatorCriteria();
        criteria.setCriteria(searchForm.getValueAsString(SEARCH_ITEM_NAME));
        criteria.setTitle(advancedSearchForm.getValueAsString(IndicatorDS.TITLE));
        criteria.setProductionVersionProcStatus(CommonUtils.getIndicatorProcStatusEnum(advancedSearchForm.getValueAsString(IndicatorDS.PROC_STATUS)));
        criteria.setDiffusionVersionProcStatus(CommonUtils.getIndicatorProcStatusEnum(advancedSearchForm.getValueAsString(IndicatorDS.PROC_STATUS_DIFF)));

        criteria.setCategoryElementCode(getCategoryElementCode());

        String notifyPopulationErrors = advancedSearchForm.getValueAsString(IndicatorDS.NOTIFY_POPULATION_ERRORS);
        if (!StringUtils.isBlank(notifyPopulationErrors)) {
            criteria.setNotifyPopulationErrors(new Boolean(notifyPopulationErrors));
        }

        String isMainIndicator = advancedSearchForm.getValueAsString(IndicatorDS.MAIN_INDICATOR);
        if (!StringUtils.isBlank(isMainIndicator)) {
            criteria.setIsMainIndicator(Boolean.valueOf(isMainIndicator));
        }

        IndicatorCriteriaOrderEnum indicatorCriteriaOrderEnum = CommonUtils.getIndicatorCriteriaOrderEnum(advancedSearchForm.getValueAsString(IndicatorDS.ORDER_BY));
        if (indicatorCriteriaOrderEnum != null) {
            OrderTypeEnum orderTypeEnum = CommonUtils.getOrderTypeEnum(advancedSearchForm.getValueAsString(IndicatorDS.ORDER_TYPE));
            criteria.setOrders(ClientCriteriaUtils.buildCriteriaOrder(orderTypeEnum, indicatorCriteriaOrderEnum));
        }

        return criteria;
    }

    private String getCategoryElementCode() {
        if (categoryElementSelectItem != null) {
            ExternalItemDto categoryElement = categoryElementSelectItem.getValue();
            if (categoryElementSelectItem.getValue() != null) {
                return categoryElement.getCode();
            }
        }
        return null;
    }

    public void setCategoryElementExternalItem(List<ExternalItemDto> categoryElementExternalItem, int firstResult, int totalResults) {
        categoryElementSelectItem.setCategoryElementExternalItem(categoryElementExternalItem, firstResult, totalResults);
    }

    public void setUiHandlers(IndicatorListUiHandler uiHandlers) {
        this.uiHandlers = uiHandlers;
        categoryElementSelectItem.setUiHandlers(uiHandlers);
    }

    public IndicatorListUiHandler getUiHandlers() {
        return uiHandlers;
    }
}
