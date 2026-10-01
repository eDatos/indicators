package es.gobcan.istac.indicators.web.client.widgets;

import static es.gobcan.istac.indicators.web.client.IndicatorsWeb.getConstants;

import org.siemac.metamac.core.common.util.shared.StringUtils;
import org.siemac.metamac.web.common.client.MetamacWebCommon;
import org.siemac.metamac.web.common.client.utils.I18nMessages;
import org.siemac.metamac.web.common.client.widgets.form.fields.ExternalItemLinkItem;
import org.siemac.metamac.web.common.client.widgets.form.fields.ViewMultiLanguageTextItem;
import org.siemac.metamac.web.common.client.widgets.form.fields.ViewTextItem;

import com.smartgwt.client.widgets.form.fields.HiddenItem;

import es.gobcan.istac.indicators.core.dto.DataSourceDto;
import es.gobcan.istac.indicators.core.dto.IndicatorDto;
import es.gobcan.istac.indicators.core.dto.QuantityDto;
import es.gobcan.istac.indicators.core.dto.RateDerivationDto;
import es.gobcan.istac.indicators.core.enume.domain.QuantityTypeEnum;
import es.gobcan.istac.indicators.web.client.enums.IndicatorCalculationTypeEnum;
import es.gobcan.istac.indicators.web.client.enums.RateDerivationTypeEnum;
import es.gobcan.istac.indicators.web.client.indicator.presenter.IndicatorUiHandler;
import es.gobcan.istac.indicators.web.client.model.ds.DataSourceDS;
import es.gobcan.istac.indicators.web.client.model.ds.IndicatorDS;
import es.gobcan.istac.indicators.web.client.utils.CommonUtils;

public class ViewRateDerivationForm extends BaseRateDerivationForm {

    private RateDerivationTypeEnum rateDerivationTypeEnum;

    public ViewRateDerivationForm(String groupTitle, RateDerivationTypeEnum rateDerivationTypeEnum) {
        super(groupTitle);

        this.rateDerivationTypeEnum = rateDerivationTypeEnum;

        ViewTextItem methodType = new ViewTextItem(DataSourceDS.RATE_DERIVATION_METHOD_TYPE, getConstants().datasourceMethodType());
        methodType.setVisible(false);

        ViewTextItem methodTypeText = new ViewTextItem(DataSourceDS.RATE_DERIVATION_METHOD_TYPE + "-text", getConstants().datasourceMethodType());

        ViewTextItem method = new ViewTextItem(DataSourceDS.RATE_DERIVATION_METHOD_VIEW, getConstants().datasourceMethod());
        method.setShowIfCondition(getFormItemShowIfApplicable());

        ViewTextItem rounding = new ViewTextItem(DataSourceDS.RATE_DERIVATION_ROUNDING, getConstants().datasourceRounding());
        rounding.setShowIfCondition(getFormItemShowIfApplicable());

        // Its important to set the value of the QuantityType (no translated name!) in a hidden field. It is required by the validators (see BaseQuantityForm).
        ViewTextItem type = new ViewTextItem(IndicatorDS.QUANTITY_TYPE, getConstants().indicQuantityType());
        type.setVisible(false);

        ViewTextItem typeText = new ViewTextItem(IndicatorDS.QUANTITY_TYPE + "-text", getConstants().indicQuantityType());

        ExternalItemLinkItem unitItem = new ExternalItemLinkItem(IndicatorDS.QUANTITY_UNIT, getConstants().indicQuantityUnit());
        unitItem.setShowIfCondition(getFormItemShowIfApplicable());

        ViewMultiLanguageTextItem unitMultiplier = new ViewMultiLanguageTextItem(IndicatorDS.QUANTITY_UNIT_MULTIPLIER, getConstants().indicQuantityUnitMultiplier());
        unitMultiplier.setShowIfCondition(getFormItemShowIfApplicable());

        ViewTextItem sigDigits = new ViewTextItem(IndicatorDS.QUANTITY_SIGNIFICANT_DIGITS, getConstants().indicQuantitySignificantDigits());
        sigDigits.setShowIfCondition(getFormItemShowIfApplicable());

        ViewTextItem decPlaces = new ViewTextItem(IndicatorDS.QUANTITY_DECIMAL_PLACES, getConstants().indicQuantityDecimalPlaces());
        decPlaces.setShowIfCondition(getFormItemShowIfApplicable());

        ViewTextItem min = new ViewTextItem(IndicatorDS.QUANTITY_MINIMUM, getConstants().indicQuantityMinimum());
        min.setShowIfCondition(getMinIfFunction());

        ViewTextItem max = new ViewTextItem(IndicatorDS.QUANTITY_MAXIMUM, getConstants().indicQuantityMaximum());
        max.setShowIfCondition(getMaxIfFunction());

        ViewTextItem denominatorUuid = new ViewTextItem(IndicatorDS.QUANTITY_DENOMINATOR_INDICATOR_TEXT, getConstants().indicQuantityDenominatorIndicator());
        denominatorUuid.setShowIfCondition(getDenominatorIfFunction());

        ViewTextItem numeratorUuid = new ViewTextItem(IndicatorDS.QUANTITY_NUMERATOR_INDICATOR_TEXT, getConstants().indicQuantityNumeratorIndicator());
        numeratorUuid.setShowIfCondition(getNumeratorIfFunction());

        HiddenItem isPercentange = new HiddenItem(IndicatorDS.QUANTITY_IS_PERCENTAGE);

        ViewTextItem isPercentangeText = new ViewTextItem(IndicatorDS.QUANTITY_IS_PERCENTAGE_TEXT, getConstants().indicQuantityIsPercentage());
        isPercentange.setShowIfCondition(getIsPercentageIfFunction());

        ViewMultiLanguageTextItem percentageOf = new ViewMultiLanguageTextItem(IndicatorDS.QUANTITY_PERCENTAGE_OF, getConstants().indicQuantityPercentageOf());
        percentageOf.setShowIfCondition(getPercentageOfIfFunction());

        setFields(methodType, methodTypeText, method, rounding, type, typeText, unitItem, unitMultiplier, sigDigits, decPlaces, min, max, denominatorUuid, numeratorUuid, isPercentange,
                isPercentangeText, percentageOf);
    }

    public void setValue(RateDerivationDto rateDerivationDto) {
        clearValues();

        String methodType = null;
        if (rateDerivationDto.getMethodType() != null) {
            methodType = rateDerivationDto.getMethodType().name();
        } else {
            methodType = NOT_APPLICABLE;
        }

        setValue(DataSourceDS.RATE_DERIVATION_METHOD_TYPE, methodType);

        setValue(DataSourceDS.RATE_DERIVATION_METHOD_TYPE + "-text", I18nMessages.get(CommonUtils.RATE_DERIVATION_METHOD_TYPE_ENUM_PREFIX + methodType, methodType));

        if (DataSourceDto.isObsValue(rateDerivationDto.getMethod())) {
            setValue(DataSourceDS.RATE_DERIVATION_METHOD_VIEW, getConstants().dataSourceObsValue());
        } else {
            setValue(DataSourceDS.RATE_DERIVATION_METHOD_VIEW, rateDerivationDto.getMethod());
        }

        setValue(DataSourceDS.RATE_DERIVATION_ROUNDING,
                rateDerivationDto.getRounding() != null ? CommonUtils.getEditionLocaleEnumName(CommonUtils.RATE_DERIVATION_ROUNDING_ENUM_PREFIX, rateDerivationDto.getRounding()) : new String());

        QuantityDto quantityDto = rateDerivationDto.getQuantity();

        if (quantityDto != null) {
            setValue(IndicatorDS.QUANTITY_TYPE, quantityDto.getType() != null ? quantityDto.getType().toString() : "");
            setValue(IndicatorDS.QUANTITY_TYPE + "-text", quantityDto.getType() != null ? CommonUtils.getEditionLocaleEnumName(CommonUtils.QUANTITY_TYPE_ENUM_PREFIX, quantityDto.getType()) : "");
            setValue(IndicatorDS.QUANTITY_UNIT, quantityDto.getUnit());
            setValue(IndicatorDS.QUANTITY_UNIT_MULTIPLIER, quantityDto.getUnitMultiplierLabel());
            setValue(IndicatorDS.QUANTITY_SIGNIFICANT_DIGITS, quantityDto.getSignificantDigits() != null ? quantityDto.getSignificantDigits().toString() : "");
            setValue(IndicatorDS.QUANTITY_DECIMAL_PLACES, quantityDto.getDecimalPlaces() != null ? quantityDto.getDecimalPlaces().toString() : "");
            setValue(IndicatorDS.QUANTITY_MINIMUM, quantityDto.getMinimum() != null ? quantityDto.getMinimum().toString() : "");
            setValue(IndicatorDS.QUANTITY_MAXIMUM, quantityDto.getMaximum() != null ? quantityDto.getMaximum().toString() : "");

            setValue(IndicatorDS.QUANTITY_DENOMINATOR_INDICATOR_TEXT, ""); // Value set in setDenominatorIndicator method
            if (!StringUtils.isBlank(quantityDto.getDenominatorIndicatorUuid())) {
                if (uiHandlers instanceof IndicatorUiHandler) {
                    ((IndicatorUiHandler) uiHandlers).retrieveRateIndicator(quantityDto.getDenominatorIndicatorUuid(), rateDerivationTypeEnum, IndicatorCalculationTypeEnum.DENOMINATOR);
                }
            }

            setValue(IndicatorDS.QUANTITY_NUMERATOR_INDICATOR_TEXT, ""); // Value set in setNumeratorIndicator method
            if (!StringUtils.isBlank(quantityDto.getNumeratorIndicatorUuid())) {
                if (uiHandlers instanceof IndicatorUiHandler) {
                    ((IndicatorUiHandler) uiHandlers).retrieveRateIndicator(quantityDto.getNumeratorIndicatorUuid(), rateDerivationTypeEnum, IndicatorCalculationTypeEnum.NUMERATOR);
                }
            }

            setValue(IndicatorDS.QUANTITY_IS_PERCENTAGE, quantityDto.getIsPercentage() != null ? quantityDto.getIsPercentage() : false);

            setValue(IndicatorDS.QUANTITY_IS_PERCENTAGE_TEXT,
                    quantityDto.getIsPercentage() != null ? (quantityDto.getIsPercentage() ? MetamacWebCommon.getConstants().yes() : MetamacWebCommon.getConstants().no()) : "");
            setValue(IndicatorDS.QUANTITY_PERCENTAGE_OF, quantityDto.getPercentageOf());
        }
    }

    public void prepareNewRate(QuantityTypeEnum quantityType) {
        setValue(DataSourceDS.RATE_DERIVATION_METHOD_TYPE, NOT_APPLICABLE);
        setValue(DataSourceDS.RATE_DERIVATION_METHOD_TYPE + "-text", I18nMessages.get(CommonUtils.RATE_DERIVATION_METHOD_TYPE_ENUM_PREFIX + NOT_APPLICABLE, NOT_APPLICABLE));
        setValue(IndicatorDS.QUANTITY_TYPE + "-text", quantityType != null ? CommonUtils.getEditionLocaleEnumName(CommonUtils.QUANTITY_TYPE_ENUM_PREFIX, quantityType) : "");
    }

    public void setNumeratorIndicator(IndicatorDto indicatorDto) {
        setValue(IndicatorDS.QUANTITY_NUMERATOR_INDICATOR_TEXT, CommonUtils.getIndicatorText(indicatorDto.getCode(), indicatorDto.getTitle()));
    }

    public void setDenominatorIndicator(IndicatorDto indicatorDto) {
        setValue(IndicatorDS.QUANTITY_DENOMINATOR_INDICATOR_TEXT, CommonUtils.getIndicatorText(indicatorDto.getCode(), indicatorDto.getTitle()));
    }

}
