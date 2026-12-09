package company.tap.tapcardformkit.open.web_wrapper.internal


/**

Copyright (c) 2020    Tap Payments.
All rights
reserved.
 **/
enum class TapFont {
    latoThin,
    latoLight,
    latoMedium,
    latoRegular,
    latoBold,

    RobotoThin,
    RobotoLight,
    RobotoMedium,
    RobotoRegular,
    RobotoBold,

    TajawalThin,
    TajawalLight,
    TajawalMedium,
    TajawalRegular,
    TajawalBold,


    ArabicTajawalRegular,
    ArabicTajawalMedium,
    ArabicTajawalBold,

    SystemDefault;



    companion object {
        fun tapFontType(tapFont: TapFont):String {
            return when(tapFont){
                RobotoRegular -> "fonts/Roboto-Regular.ttf"
                RobotoThin ->"fonts/Roboto-Thin.ttf"
                RobotoLight ->"fonts/Roboto-Light.ttf"
                RobotoMedium ->"fonts/Roboto-Medium.ttf"
                RobotoBold ->"fonts/Roboto-Bold.ttf"

                TajawalRegular -> "fonts/Tajawal-Medium.ttf"
                // There is no Tajawal-Thin file; ExtraLight is the lightest one shipped.
                TajawalThin ->"fonts/Tajawal-ExtraLight.ttf"
                TajawalLight ->"fonts/Tajawal-Regular.ttf"
                TajawalMedium ->"fonts/Tajawal-Medium.ttf"
                TajawalBold ->"fonts/Tajawal-Bold.ttf"

                latoBold ->"fonts/Lato-Bold.ttf"
                latoLight ->"fonts/Lato-Light.ttf"
                latoRegular ->"fonts/Lato-Regular.ttf"
                latoThin ->"fonts/Lato-Light.ttf"
                // There is no Lato-Medium file; Regular is the closest weight shipped.
                latoMedium ->"fonts/Lato-Regular.ttf"

                ArabicTajawalRegular ->"fonts/Tajawal-Medium.ttf"
                ArabicTajawalMedium ->"fonts/Tajawal-Medium.ttf"
                ArabicTajawalBold ->"fonts/Tajawal-Bold.ttf"

                else->"fonts/Roboto-Regular.ttf"
            }
        }
    }


}





