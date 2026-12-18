# ---------------------------- IMPORT REQUIRED LIBRARIES ----------------------------
import sys
import os
import hashlib
import requests
import threading
import json
import re
import traceback
from datetime import datetime, timedelta

# ---------------------------- GAPGPT API CONFIGURATION ----------------------------
# Get API key from environment variable, fallback to default if not set
GAPGPT_API_KEY = os.getenv('GAPGPT_API_KEY', 'sk-2zegKL0WeuaoGVykyv0Q3CiLGem6AaGjKOlG9Z25N55Xyi4o')
GAPGPT_BASE_URL = os.getenv('GAPGPT_BASE_URL', 'https://api.gapgpt.app/v1')

def call_gapgpt(messages, system_prompt=None, max_tokens=800):
    """
    Call GapGPT API (GPT-4o) with a chat completions request.
    
    Args:
        messages: List of message dicts with 'role' and 'content'
        system_prompt: Optional system instruction string
        max_tokens: Maximum tokens in response
    
    Returns:
        String response from the AI model
    """
    msgs = []
    # Add system prompt if provided
    if system_prompt:
        msgs.append({"role": "system", "content": system_prompt})
    msgs.extend(messages)
    
    try:
        # Build request payload
        payload = {
            "model": "gpt-4o",
            "messages": msgs,
            "max_tokens": max_tokens,
            "temperature": 0.4,
        }
        
        # Send POST request to API endpoint
        resp = requests.post(
            f"{GAPGPT_BASE_URL.rstrip('/')}/chat/completions",
            headers={
                "Authorization": f"Bearer {GAPGPT_API_KEY}",
                "Content-Type": "application/json"
            },
            json=payload,
            timeout=60
        )
        resp.raise_for_status()  # Raise exception for HTTP errors
        data = resp.json()
        
        # Extract and return the assistant's reply
        return data["choices"][0]["message"]["content"].strip()
    except Exception as e:
        raise Exception(f"GapGPT request failed: {e}")

# ---------------------------- NUMBER FORMATTING HELPERS ----------------------------
def format_number_input(line_edit):
    """
    Connect to a QLineEdit to auto-format numbers with thousand separators (dots).
    Example: 1000000 -> 1.000.000
    """
    def on_text_changed(text):
        # Remove all non-digit characters
        digits = re.sub(r'[^\d]', '', text)
        if digits:
            # Format with commas then replace commas with dots (Persian style)
            formatted = '{:,}'.format(int(digits)).replace(',', '.')
        else:
            formatted = ''
        
        # Update text without triggering recursive signals
        if formatted != text:
            cursor_pos = len(formatted)
            line_edit.blockSignals(True)
            line_edit.setText(formatted)
            line_edit.setCursorPosition(cursor_pos)
            line_edit.blockSignals(False)
    
    line_edit.textChanged.connect(on_text_changed)

def parse_formatted_number(text):
    """
    Parse a dot-formatted number string back to float.
    Example: '1.000.000' -> 1000000.0
    """
    clean = re.sub(r'[^\d]', '', text)
    if clean:
        return float(clean)
    raise ValueError("empty")

# ---------------------------- TRANSLATION HELPER ----------------------------
def tr(key):
    """Get translated text for current language"""
    return TEXTS[current_language].get(key, key)

def tr3(fa_text, en_text, zh_text):
    """Pick inline text for the current language among Persian (fa), English (en) and Chinese (zh).
    Used for one-off strings that aren't in the TEXTS dictionary."""
    if current_language == "fa":
        return fa_text
    elif current_language == "zh":
        return zh_text
    return en_text

# Languages supported by the app, in toggle order, with their flag icons
LANGUAGE_CYCLE = ["fa", "en", "zh"]
LANGUAGE_FLAGS = {"fa": "🇮🇷", "en": "🇬🇧", "zh": "🇨🇳"}

# ---------------------------- CURRENCY FLAGS FOR DISPLAY ----------------------------
currency_flags = {
    "IRR": "🇮🇷",
    "USD": "🇺🇸",
    "EUR": "🇪🇺",
    "GBP": "🇬🇧",
    "TRY": "🇹🇷",
    "CNY": "🇨🇳",
    "AED": "🇦🇪",
    "CAD": "🇨🇦",
    "AUD": "🇦🇺",
    "JPY": "🇯🇵",
    "CHF": "🇨🇭",
    "RUB": "🇷🇺",
    "INR": "🇮🇳",
    "BRL": "🇧🇷",
    "KRW": "🇰🇷",
}

# ---------------------------- PYQT5 IMPORTS ----------------------------
from PyQt5.QtWidgets import (
    QApplication, QMainWindow, QWidget, QVBoxLayout, QHBoxLayout, QGridLayout,
    QLabel, QLineEdit, QPushButton, QFrame, QStackedWidget, QScrollArea,
    QMessageBox, QDialog, QFormLayout, QDialogButtonBox, QFileDialog,
    QGraphicsDropShadowEffect, QTableWidget, QTableWidgetItem,
    QHeaderView, QComboBox, QProgressBar, QMenu, QAction, QGroupBox
)
from PyQt5.QtCore import Qt, QTimer, QPropertyAnimation, QEasingCurve, QRect, QPoint, pyqtProperty
from PyQt5.QtGui import QFont, QFontDatabase, QIcon, QPixmap, QColor, QLinearGradient, QPainter, QBrush, QPen

# ---------------------------- MATPLOTLIB CONFIGURATION ----------------------------
import matplotlib
matplotlib.use('Qt5Agg')
from matplotlib.figure import Figure
from matplotlib.backends.backend_qt5agg import FigureCanvasQTAgg as FigureCanvas

# ---------------------------- CUSTOM FONT LOADING ----------------------------
def load_persian_font():
    """Load Persian/Arabic friendly font if available, fallback to Segoe UI"""
    font_files = ["Vazir.ttf", "Vazir-Medium.ttf", "Samim.ttf", "Shabnam.ttf"]
    for font_file in font_files:
        if os.path.exists(font_file):
            font_id = QFontDatabase.addApplicationFont(font_file)
            if font_id != -1:
                font_family = QFontDatabase.applicationFontFamilies(font_id)[0]
                return QFont(font_family, 11)
    return QFont("Segoe UI", 11)

# ---------------------------- GLOBAL VARIABLES ----------------------------
current_language = "fa"  # 'fa' for Persian, 'en' for English, 'zh' for Chinese
goal_achieved_notified = False  # Track if goal achievement notification was shown

# Currency information: code -> {display names in fa/en/zh, symbol}
currency_info = {
    "IRR": {"fa": "ريال", "en": "Rial", "zh": "里亚尔", "symbol": "﷼"},
    "USD": {"fa": "دلار", "en": "Dollar", "zh": "美元", "symbol": "$"},
    "EUR": {"fa": "یورو", "en": "Euro", "zh": "欧元", "symbol": "€"},
    "GBP": {"fa": "پوند", "en": "Pound", "zh": "英镑", "symbol": "£"},
    "TRY": {"fa": "لیر", "en": "Lira", "zh": "里拉", "symbol": "₺"},
    "CNY": {"fa": "یوان", "en": "Yuan", "zh": "人民币", "symbol": "¥"},
    "AED": {"fa": "درهم", "en": "Dirham", "zh": "迪拉姆", "symbol": "د.إ"},
    "CAD": {"fa": "دلار کانادا", "en": "Canadian Dollar", "zh": "加拿大元", "symbol": "C$"},
    "AUD": {"fa": "دلار استرالیا", "en": "Australian Dollar", "zh": "澳大利亚元", "symbol": "A$"},
    "JPY": {"fa": "ین", "en": "Yen", "zh": "日元", "symbol": "¥"},
    "CHF": {"fa": "فرانک", "en": "Franc", "zh": "瑞士法郎", "symbol": "CHF"},
    "RUB": {"fa": "روبل", "en": "Ruble", "zh": "卢布", "symbol": "₽"},
    "INR": {"fa": "روپیه", "en": "Rupee", "zh": "卢比", "symbol": "₹"},
    "BRL": {"fa": "رئال برزیل", "en": "Brazilian Real", "zh": "巴西雷亚尔", "symbol": "R$"},
    "KRW": {"fa": "وون", "en": "Won", "zh": "韩元", "symbol": "₩"}
}

# ==================== TRANSLATION DICTIONARY ====================
# Contains all UI text in Persian (fa), English (en) and Chinese (zh)
TEXTS = {
    "fa": {
        "title": "مدیریت مالی مدرن",
        "theme": "تغییر تم",
        "currency": "واحد پولی:",
        "language": "زبان:",
        "transactions": "تراکنش‌ها",
        "charts": "نمودارها",
        "report": "گزارش مالی",
        "income_title": "ثبت درآمد",
        "income_placeholder": "مبلغ درآمد",
        "add_income": "ثبت درآمد",
        "expense_title": "ثبت هزینه",
        "expense_amount_placeholder": "مبلغ هزینه",
        "expense_category_placeholder": "دسته‌بندی هزینه",
        "add_expense": "ثبت هزینه",
        "loan_title": "ثبت وام",
        "loan_name_placeholder": "نام وام (اختیاری)",
        "loan_amount_placeholder": "مبلغ وام",
        "monthly_payment_placeholder": "قسط ماهانه",
        "remaining_months_placeholder": "تعداد ماه‌های باقی‌مانده",
        "add_loan": "ثبت وام",
        "chart_comparison": "مقایسه کلی",
        "chart_distribution": "توزیع هزینه‌ها",
        "chart_financial": "وضعیت مالی",
        "total_income": "درآمد کل",
        "total_expense": "هزینه کل",
        "monthly_payment": "قسط ماهانه",
        "balance": "موجودی",
        "expense_details": "جزئیات هزینه‌ها بر اساس دسته‌بندی",
        "no_expense_data": "هیچ هزینه‌ای ثبت نشده است",
        "no_chart_data": "داده‌ای برای نمایش وجود ندارد",
        "ok_button": "باشه",
        "cancel_button": "انصراف",
        "error_amount": "لطفاً مبلغ صحیح وارد کنید",
        "error_category": "لطفاً دسته‌بندی وارد کنید",
        "error_input": "لطفاً اطلاعات صحیح وارد کنید",
        "success_income": "درآمد با موفقیت ثبت شد",
        "success_expense": "هزینه با موفقیت ثبت شد",
        "success_loan": "وام با موفقیت ثبت شد",
        "login_title": "ورود به سیستم",
        "signup_title": "ثبت‌نام",
        "username": "نام کاربری:",
        "password": "رمز عبور:",
        "confirm_password": "تأیید رمز عبور:",
        "login_btn": "ورود",
        "signup_btn": "ثبت‌نام",
        "logout_btn": "خروج",
        "no_account": "حساب کاربری ندارید؟",
        "have_account": "حساب کاربری دارید؟",
        "register": "ثبت‌نام کنید",
        "login": "ورود",
        "current_user": "کاربر: ",
        "welcome": "خوش آمدید",
        "clear_monthly_btn": "پاک کردن داده‌های ماه قبل",
        "delete_loan_btn": "حذف وام کامل‌شده",
        "confirm_clear": "آیا از پاک کردن داده‌های ماه قبل اطمینان دارید؟",
        "confirm_delete": "آیا از حذف وام کامل‌شده اطمینان دارید؟",
        "success_clear": "داده‌های ماه قبل با موفقیت پاک شد",
        "success_delete": "وام کامل‌شده با موفقیت حذف شد",
        "no_previous_data": "داده‌ای از ماه قبل وجود ندارد",
        "no_completed_loans": "وام کامل‌شده‌ای وجود ندارد",
        "login_error": "نام کاربری یا رمز عبور اشتباه است",
        "signup_error": "ثبت‌نام انجام نشد. نام کاربری ممکن است تکراری باشد",
        "password_mismatch": "رمز عبور و تأیید آن مطابقت ندارند",
        "signup_success": "ثبت‌نام با موفقیت انجام شد",
        "menu_title": "منو",
        "change_password": "تغییر رمز عبور",
        "about": "درباره برنامه",
        "export_data": "خروجی گرفتن از داده‌ها",
        "help": "راهنما",
        "creators": "سازندگان:",
        "currency_rates": "نرخ ارز",
        "refresh_rates": "بروزرسانی نرخ‌ها",
        "analysis": "تحلیل مالی",
        "amount": "مبلغ",
        "date": "تاریخ",
        "category": "دسته‌بندی",
        "name": "نام",
        "delete": "حذف",
        "edit": "ویرایش",
        "no_data": "داده‌ای موجود نیست",
        "old_password": "رمز عبور قدیمی:",
        "new_password": "رمز عبور جدید:",
        "confirm_new_password": "تأیید رمز عبور جدید:",
        "change": "تغییر",
        "password_changed": "رمز عبور با موفقیت تغییر یافت",
        "password_error": "رمز عبور قدیمی اشتباه است",
        "export_success": "داده‌ها با موفقیت ذخیره شد",
        "about_title": "درباره برنامه",
        "about_text": "برنامه مدیریت مالی مدرن\nنسخه 3.0\n\nدرباره برنامه\n\nاین برنامه یک نرم‌افزار مدیریت مالی شخصی است که با هدف کمک به کاربران برای مدیریت بهتر درآمد، هزینه‌ها و برنامه‌ریزی مالی طراحی شده است.\n\nاین پروژه توسط کسرا کمندی و شایان فلاح کهن، دانش‌آموزان مدرسه علامه حلی ۵ تهران توسعه یافته است.\n\nویژگی‌ها:\n• مدیریت درآمد و هزینه\n• سیستم مدیریت وام\n• نمودارها و گزارش‌های تعاملی\n• تحلیل هوشمند مالی\n• پشتیبانی از چند ارز\n• سیستم پشتیبان‌گیری از اطلاعات\n• رابط کاربری فارسی، انگلیسی و چینی\n• نمایش نرخ ارز\n• دستیار هوش مصنوعی\n\nپشتیبانی:\nkasrakk2012@gmail.com\nshayan.kohan35@gmail.com\n\n© 2026 PyCash Team — All Rights Reserved",
        "help_title": "راهنمای استفاده",
        "help_text": "1. ابتدا ثبت‌نام کنید یا وارد شوید\n2. در بخش 'تراکنش‌ها' می‌توانید درآمد، هزینه و وام ثبت کنید\n3. در بخش 'نمودارها' می‌توانید نمودارهای مختلف را مشاهده کنید\n4. در بخش 'گزارش مالی' خلاصه‌ای از وضعیت مالی خود را ببینید\n5. در بخش 'نرخ ارز' می‌توانید نرخ روز ارزها را مشاهده کنید\n6. در بخش 'تحلیل مالی' تحلیل هوشمند از هزینه‌های خود دریافت کنید",
        "currency_name": "نام ارز",
        "rate_to_usd": "نرخ به دلار",
        "last_update": "آخرین بروزرسانی",
        "rates_updated": "نرخ ارزها بروزرسانی شد",
        "financial_health_score": "امتیاز سلامت مالی",
        "key_statistics": "آمار کلیدی",
        "savings_rate": "نرخ پس‌انداز",
        "avg_monthly_spend": "میانگین هزینه ماهانه",
        "recommendations": "توصیه‌ها",
        "rec_low_savings": "نرخ پس‌انداز شما پایین است. سعی کنید حداقل ۲۰٪ از درآمد خود را پس‌انداز کنید.",
        "rec_improve_spending": "سعی کنید هزینه‌های غیرضروری را کاهش دهید.",
        "rec_spending_increase": "هزینه‌های شما نسبت به ماه قبل افزایش یافته است. مراقب باشید.",
        "status_excellent": "عالی! وضعیت مالی شما بسیار خوب است.",
        "status_good": "خوب. می‌توانید بهتر هم باشید.",
        "status_need_improvement": "نیاز به بهبود دارید. هزینه‌های خود را بررسی کنید.",
        "trend": "روند",
        "spending_trend": "روند هزینه‌ها",
        "increasing": "صعودی",
        "decreasing": "نزولی",
        "stable": "پایدار",
        "target_savings": "هدف پس‌انداز",
        "current_savings": "پس‌انداز فعلی",
        "monthly_budget": "بودجه ماهانه",
        "remaining_budget": "بودجه باقی‌مانده",
        "budget_exceeded": "بودجه بیش‌ازحد مصرف شده",
        "budget_on_track": "بودجه در مسیر درست است",
        "ai_analysis": "تحلیل هوش مصنوعی",
        "ai_recommendation": "توصیه هوش مصنوعی",
        "export_csv": "خروجی CSV",
        "export_json": "خروجی JSON",
        "backup_now": "پشتیبان‌گیری الآن",
        "restore_backup": "بازیابی پشتیبان",
        "select_file": "انتخاب فایل",
        "version": "نسخه",
        "contact": "تماس با ما",
        "github": "گیت‌هاب",
        "website": "وبسایت",
        "rate_app": "امتیاز به برنامه",
        "share": "اشتراک‌گذاری",
        "privacy": "حریم خصوصی",
        "terms": "قوانین استفاده",
        "dark_mode": "حالت تاریک",
        "light_mode": "حالت روشن",
        "auto_mode": "حالت خودکار",
        "notifications": "اعلان‌ها",
        "enable_notifications": "فعال‌سازی اعلان‌ها",
        "daily_summary": "خلاصه روزانه",
        "budget_alerts": "هشدار بودجه",
        "payment_reminders": "یادآوری پرداخت",
        "data_encryption": "رمزنگاری داده‌ها",
        "enable_encryption": "فعال‌سازی رمزنگاری",
        "two_factor_auth": "احراز هویت دو مرحله‌ای",
        "enable_2fa": "فعال‌سازی ۲FA",
        "delete_account": "حذف حساب",
        "confirm_delete_account": "آیا مطمئنید می‌خواهید حساب خود را حذف کنید؟ این عمل غیرقابل بازگشت است.",
        "account_deleted": "حساب با موفقیت حذف شد",
        "search": "جستجو",
        "filter": "فیلتر",
        "sort": "مرتب‌سازی",
        "sort_by_date": "مرتب بر اساس تاریخ",
        "sort_by_amount": "مرتب بر اساس مبلغ",
        "sort_by_category": "مرتب بر اساس دسته‌بندی",
        "filter_by_date": "فیلتر بر اساس تاریخ",
        "filter_by_category": "فیلتر بر اساس دسته‌بندی",
        "filter_by_amount": "فیلتر بر اساس مبلغ",
        "all_categories": "همه دسته‌ها",
        "all_dates": "همه تاریخ‌ها",
        "custom_range": "بازه سفارشی",
        "from_date": "از تاریخ",
        "to_date": "تا تاریخ",
        "apply_filter": "اعمال فیلتر",
        "clear_filter": "پاک کردن فیلتر",
        "statistics": "آمار",
        "transactions_count": "تعداد تراکنش‌ها",
        "average_transaction": "میانگین تراکنش",
        "largest_transaction": "بزرگترین تراکنش",
        "smallest_transaction": "کوچکترین تراکنش",
        "most_used_category": "پرکاربردترین دسته",
        "monthly_summary": "خلاصه ماهانه",
        "weekly_summary": "خلاصه هفتگی",
        "yearly_summary": "خلاصه سالانه",
        "income_vs_expense": "درآمد در مقابل هزینه",
        "savings_goal": "هدف پس‌انداز",
        "set_savings_goal": "تعیین هدف پس‌انداز",
        "goal_amount": "مبلغ هدف",
        "goal_date": "تاریخ هدف",
        "current_progress": "پیشرفت فعلی",
        "days_remaining": "روزهای باقی‌مانده",
        "goal_achieved": "هدف محقق شد!",
        "behind_schedule": "از برنامه عقب هستید",
        "ahead_of_schedule": "از برنامه جلو هستید",
        "on_schedule": "در مسیر برنامه",
        "total_income_last_month": "درآمد ماه گذشته",
        "total_expense_last_month": "هزینه ماه گذشته",
        "total_income_this_month": "درآمد این ماه",
        "total_expense_this_month": "هزینه این ماه",
        "income_growth": "رشد درآمد",
        "expense_growth": "رشد هزینه",
        "top_spending_category": "دسته‌بندی با بیشترین هزینه",
        "budget_recommendation": "توصیه بودجه‌بندی",
        "monthly_summary_analysis": "خلاصه تحلیل ماهانه",
        "currency_code": "کد ارز",
        "rate": "نرخ",
        "loading": "در حال بارگذاری...",
        "data_cleared": "داده‌ها پاک شد",
        "loan_deleted": "وام حذف شد",
        "income_added": "درآمد اضافه شد",
        "expense_added": "هزینه اضافه شد",
        "loan_added": "وام اضافه شد",
        "optional_description": "توضیحات (اختیاری)",
        "annual_interest_rate": "نرخ بهره سالانه (%)",
        "data_management": "مدیریت داده‌ها",
        "data_clearing": "پاک کردن داده‌ها",
        "loan_management": "مدیریت وام‌ها",
        "logout": "خروج از سیستم",
        "manage_data": "مدیریت داده‌ها",
        "loan_payment": "پرداخت وام",
        "remaining": "باقی‌مانده",
        "completed": "تکمیل شده",
        "active": "فعال",
        "inactive": "غیرفعال",
        "description": "توضیحات",
        "optional": "اختیاری",
        "required": "الزامی",
        "month": "ماه",
        "year": "سال",
        "week": "هفته",
        "day": "روز",
        "hour": "ساعت",
        "minute": "دقیقه",
        "second": "ثانیه",
        "january": "ژانویه",
        "february": "فوریه",
        "march": "مارس",
        "april": "آوریل",
        "may": "مه",
        "june": "ژوئن",
        "july": "ژوئیه",
        "august": "اوت",
        "september": "سپتامبر",
        "october": "اکتبر",
        "november": "نوامبر",
        "december": "دسامبر",
        "settings_saved": "تنظیمات ذخیره شد",
        "connection_error": "خطا در اتصال",
        "update_available": "بروزرسانی موجود است",
        "no_update": "بروزرسانی موجود نیست",
        "checking_update": "در حال بررسی بروزرسانی",
        "update": "بروزرسانی",
        "skip": "رد کردن",
        "install": "نصب",
        "later": "بعداً",
        "now": "الآن",
        "never": "هرگز",
        "always": "همیشه",
        "sometimes": "گاهی",
        "rarely": "به ندرت",
        "often": "اغلب",
        "very_often": "خیلی اغلب",
        "yes": "بله",
        "no": "خیر",
        "confirm": "تأیید",
        "back": "بازگشت",
        "next": "بعدی",
        "previous": "قبلی",
        "finish": "پایان",
        "start": "شروع",
        "stop": "توقف",
        "pause": "توقف موقت",
        "resume": "ادامه",
        "restart": "راه‌اندازی مجدد",
        "exit": "خروج",
        "close": "بستن",
        "open": "باز کردن",
        "save": "ذخیره",
        "load": "بارگذاری",
        "import_data": "وارد کردن",
        "export": "صادر کردن",
        "print": "چاپ",
        "preview": "پیش‌نمایش",
        "send": "ارسال",
        "receive": "دریافت",
        "upload": "آپلود",
        "download": "دانلود",
        "sync": "همگام‌سازی",
        "refresh": "تازه‌سازی",
        "search_placeholder": "جستجو...",
        "filter_placeholder": "فیلتر...",
        "sort_placeholder": "مرتب‌سازی...",
        "no_results": "نتیجه‌ای یافت نشد",
        "try_again": "دوباره تلاش کنید",
        "loading_data": "در حال بارگذاری داده‌ها",
        "processing": "در حال پردازش",
        "please_wait": "لطفاً منتظر بمانید",
        "operation_completed": "عملیات تکمیل شد",
        "operation_failed": "عملیات ناموفق بود",
        "success": "موفق",
        "failure": "شکست",
        "warning": "هشدار",
        "info": "اطلاعات",
        "debug": "اشکال‌زدایی",
        "error": "خطا",
        "critical": "بحرانی",
        "fatal": "مهلک",
        "unknown": "ناشناخته",
        "not_available": "موجود نیست",
        "coming_soon": "به زودی",
        "under_development": "در حال توسعه",
        "beta": "بتا",
        "stable_version": "پایدار",
        "experimental": "آزمایشی",
        "deprecated": "منسوخ شده",
        "legacy": "قدیمی",
        "modern_ui": "مدرن",
        "classic_ui": "کلاسیک",
        "new_version": "جدید",
        "old_version": "قدیمی",
        "current_version": "فعلی",
        "previous_version": "نسخه قبلی",
        "latest_version": "آخرین نسخه",
        "update_now": "همین حالا بروزرسانی کنید",
        "check_for_updates": "بررسی بروزرسانی‌ها",
        "auto_update": "بروزرسانی خودکار",
        "manual_update": "بروزرسانی دستی",
        "checking": "در حال بررسی",
        "up_to_date": "به روز",
        "out_of_date": "قدیمی",
        "security_update": "بروزرسانی امنیتی",
        "feature_update": "بروزرسانی ویژگی‌ها",
        "bug_fix": "رفع اشکال",
        "performance_improvement": "بهبود عملکرد",
        "new_feature": "ویژگی جدید",
        "breaking_change": "تغییر شکست‌آور",
        "compatibility": "سازگاری",
        "requirements": "نیازمندی‌ها",
        "prerequisites": "پیش‌نیازها",
        "installation": "نصب",
        "uninstallation": "حذف نصب",
        "configuration": "پیکربندی",
        "customization": "سفارشی‌سازی",
        "personalization": "شخصی‌سازی",
        "optimization": "بهینه‌سازی",
        "maintenance": "نگهداری",
        "troubleshooting": "عیب‌یابی",
        "support": "پشتیبانی",
        "documentation": "مستندات",
        "tutorial": "آموزش",
        "guide": "راهنما",
        "faq": "سوالات متداول",
        "contact_support": "تماس با پشتیبانی",
        "report_issue": "گزارش مشکل",
        "request_feature": "درخواست ویژگی",
        "feedback": "بازخورد",
        "rating": "امتیاز",
        "review": "نقد و بررسی",
        "testimonials": "نظرات",
        "case_studies": "مطالعات موردی",
        "white_papers": "مقالات سفید",
        "blog": "وبلاگ",
        "news": "اخبار",
        "events": "رویدادها",
        "webinars": "وبینارها",
        "conferences": "کنفرانس‌ها",
        "workshops": "کارگاه‌ها",
        "training": "آموزش",
        "certification": "گواهینامه",
        "partnership": "همکاری",
        "affiliate": "وابسته",
        "reseller": "فروشنده مجدد",
        "distributor": "توزیع‌کننده",
        "vendor": "فروشنده",
        "supplier": "تأمین‌کننده",
        "manufacturer": "تولیدکننده",
        "developer": "توسعه‌دهنده",
        "designer": "طراح",
        "engineer": "مهندس",
        "architect": "معمار",
        "analyst": "تحلیل‌گر",
        "consultant": "مشاور",
        "specialist": "متخصص",
        "expert": "کارشناس",
        "professional": "حرفه‌ای",
        "beginner": "مبتدی",
        "intermediate": "متوسط",
        "advanced": "پیشرفته",
        "master": "استاد",
        "guru": "گورو",
        "ninja": "نینجا",
        "rockstar": "ستاره راک",
        "wizard": "جادوگر",
        "legend": "افسانه",
        "icon": "آیکون",
        "celebrity": "سلبریتی",
        "influencer": "اینفلوئنسر",
        "thought_leader": "رهبر فکری",
        "visionary": "دیدبانی",
        "innovator": "نوآور",
        "pioneer": "پیشرو",
        "trailblazer": "جاده‌گشا",
        "trendsetter": "ترندساز",
        "game_changer": "تغییردهنده بازی",
        "disruptor": "مختل‌کننده",
        "revolutionary": "انقلابی",
        "evolutionary": "تکاملی",
        "transformative": "دگرگون‌کننده",
        "impactful": "تأثیرگذار",
        "meaningful": "معنی‌دار",
        "valuable": "ارزشمند",
        "useful": "مفید",
        "helpful": "کمک‌کننده",
        "effective": "موثر",
        "efficient": "کارآمد",
        "productive": "مولد",
        "proactive": "پیش‌گیرنده",
        "reactive": "واکنشی",
        "interactive": "تعاملی",
        "responsive": "پاسخگو",
        "adaptive": "انطباقی",
        "flexible": "انعطاف‌پذیر",
        "scalable": "مقیاس‌پذیر",
        "reliable": "قابل اعتماد",
        "dependable": "قابل اتکا",
        "trustworthy": "قابل اعتماد",
        "secure": "امن",
        "safe": "ایمن",
        "protected": "محافظت شده",
        "private": "خصوصی",
        "confidential": "محرمانه",
        "secret": "مخفی",
        "hidden": "مخفی",
        "visible": "قابل مشاهده",
        "transparent": "شفاف",
        "clear": "شفاف",
        "obvious": "واضح",
        "apparent": "ظاهری",
        "evident": "آشکار",
        "manifest": "آشکار",
        "noticeable": "قابل توجه",
        "remarkable": "قابل توجه",
        "significant": "معنی‌دار",
        "important": "مهم",
        "crucial": "حیاتی",
        "critical": "بحرانی",
        "vital": "ضروری",
        "essential": "ضروری",
        "necessary": "لازم",
        "required": "الزامی",
        "mandatory": "اجباری",
        "optional": "اختیاری",
        "extra": "اضافی",
        "additional": "اضافی",
        "supplementary": "تکمیلی",
        "complementary": "مکمل",
        "alternative": "جایگزین",
        "substitute": "جایگزین",
        "replacement": "جایگزین",
        "backup": "پشتیبان",
        "redundant": "اضافی",
        "duplicate": "تکراری",
        "copy": "کپی",
        "original": "اصلی",
        "genuine": "اصلی",
        "authentic": "معتبر",
        "real": "واقعی",
        "true": "درست",
        "false": "غلط",
        "fake": "جعلی",
        "counterfeit": "جعل شده",
        "fraudulent": "متقلبانه",
        "illegal": "غیرقانونی",
        "legal": "قانونی",
        "legitimate": "مشروع",
        "valid": "معتبر",
        "invalid": "نامعتبر",
        "expired": "منقضی شده",
        "active_status": "فعال",
        "inactive_status": "غیرفعال",
        "enabled": "فعال شده",
        "disabled": "غیرفعال شده",
        "on": "روشن",
        "off": "خاموش",
        "connected": "متصل",
        "disconnected": "قطع شده",
        "online": "آنلاین",
        "offline": "آفلاین",
        "available": "موجود",
        "unavailable": "ناموجود",
        "busy": "مشغول",
        "idle": "بیکار",
        "working": "در حال کار",
        "broken": "خراب",
        "fixed": "تعمیر شده",
        "repaired": "تعمیر شده",
        "damaged": "آسیب دیده",
        "undamaged": "آسیب ندیده",
        "new_item": "جدید",
        "used_item": "استفاده شده",
        "old_item": "قدیمی",
        "ancient": "قدیمی",
        "contemporary": "معاصر",
        "present": "حال",
        "past": "گذشته",
        "future": "آینده",
        "today": "امروز",
        "yesterday": "دیروز",
        "tomorrow": "فردا",
        "now": "اکنون",
        "later": "بعداً",
        "soon": "به زودی",
        "eventually": "در نهایت",
        "never": "هرگز",
        "always": "همیشه",
        "forever": "برای همیشه",
        "temporarily": "موقتاً",
        "permanently": "دائمی",
        "briefly": "به طور خلاصه",
        "quickly": "به سرعت",
        "slowly": "به آرامی",
        "gradually": "به تدریج",
        "suddenly": "ناگهانی",
        "immediately": "فوراً",
        "instantly": "بلافاصله",
        "shortly": "به زودی",
        "momentarily": "لحظه‌ای",
        "provisionally": "موقتاً",
        "conditionally": "مشروط",
        "unconditionally": "بدون قید و شرط",
        "absolutely": "کاملاً",
        "completely": "کاملاً",
        "totally": "کاملاً",
        "entirely": "کاملاً",
        "wholly": "کاملاً",
        "fully": "کاملاً",
        "partially": "جزئی",
        "partly": "جزئی",
        "mostly": "عمدتاً",
        "mainly": "عمدتاً",
        "chiefly": "عمدتاً",
        "primarily": "اصولاً",
        "essentially": "اساساً",
        "basically": "اساساً",
        "fundamentally": "اساساً",
        "radically": "اساساً",
        "drastically": "به شدت",
        "severely": "به شدت",
        "extremely": "به شدت",
        "highly": "به شدت",
        "very": "خیلی",
        "quite": "کاملاً",
        "rather": "نسبتاً",
        "fairly": "نسبتاً",
        "somewhat": "تا حدودی",
        "slightly": "کمی",
        "a_bit": "کمی",
        "a_little": "کمی",
        "a_lot": "خیلی",
        "much": "زیاد",
        "many": "بسیار",
        "few": "کم",
        "several": "چند",
        "some": "برخی",
        "any": "هر",
        "all": "همه",
        "every": "هر",
        "each": "هر",
        "both": "هر دو",
        "either": "هر یک",
        "neither": "هیچ یک",
        "none": "هیچ",
        "no_one": "هیچ کس",
        "nothing": "هیچ چیز",
        "anything": "هر چیزی",
        "everything": "همه چیز",
        "something": "چیزی",
        "someone": "کسی",
        "everyone": "همه",
        "anyone": "هر کسی",
        "nobody": "هیچ کس",
        "somebody": "کسی",
        "everybody": "همه",
        "anybody": "هر کسی",
        "where": "کجا",
        "when": "کی",
        "why": "چرا",
        "how": "چگونه",
        "what": "چه",
        "which": "کدام",
        "who": "چه کسی",
        "whom": "چه کسی",
        "whose": "مال چه کسی",
        "wherever": "هر کجا",
        "whenever": "هر زمان",
        "whyever": "به هر دلیلی",
        "however": "با این حال",
        "whatever": "هر چه",
        "whichever": "هر کدام",
        "whoever": "هر کسی",
        "whomever": "هر کسی",
        "whosever": "مال هر کسی",
        "personality_title": "شخصیت مالی",
        "personality_risk_taker": "ریسک‌پذیر",
        "personality_risk_taker_desc": "شما در هزینه‌های خود ریسک زیادی می‌کنید و ممکن است به دنبال بازدهی بالا باشید. بهتر است تعادل را رعایت کنید.",
        "personality_saver": "پس‌اندازکار",
        "personality_saver_desc": "شخصیت اقتصادی شما محتاط است و بیشتر به فکر آینده هستید. پس‌انداز خوبی دارید، اما گاهی از لذت‌های امروز غافل نشوید.",
        "personality_investor": "سرمایه‌گذار",
        "personality_investor_desc": "شما به دنبال رشد سرمایه هستید و ترجیح می‌دهید پول خود را به کار بیندازید. با برنامه‌ریزی صحیح می‌توانید موفق باشید.",
        "personality_balanced": "متعادل",
        "personality_balanced_desc": "شخصیت مالی متعادلی دارید. هم به پس‌انداز اهمیت می‌دهید و هم از زندگی لذت می‌برید. عالی است!",
        "personality_big_spender": "پرهزینه",
        "personality_big_spender_desc": "شما عادت به خرج کردن دارید و ممکن است پس‌انداز کمی داشته باشید. سعی کنید هزینه‌های غیرضروری را کاهش دهید.",
        "goal_title": "هدف مالی",
        "goal_subject": "موضوع هدف",
        "set_goal": "تعیین هدف",
        "goal_progress": "پیشرفت هدف",
        "goal_achieved": "تبریک! شما به هدف مالی خود رسیدید!",
        "goal_percent": "درصد پیشرفت",
        "goal_remaining": "فاصله تا هدف",
        "clock_format": "%H:%M:%S %Y/%m/%d",
        "save_prompt_title": "ذخیره داده‌ها",
        "save_prompt_message": "داده‌های وارد نشده‌ای وجود دارد. آیا می‌خواهید قبل از خروج آنها را ذخیره کنید؟",
        "save_and_exit": "ذخیره و خروج",
        "exit_without_save": "خروج بدون ذخیره",
        "unsaved_entries": "موارد وارد نشده:",
        "sidebar_toggle": "بستن/باز کردن منو",
        "goal": "هدف مالی",
        "personality": "شخصیت مالی",
        "transactions_list": "لیست تراکنش‌ها",
        "type": "نوع",
        "actions": "عملیات",
        "income": "درآمد",
        "expense": "هزینه",
        "loan": "وام",
        "total_transactions": "کل تراکنش‌ها",
        "total_incomes": "تعداد درآمدها",
        "total_expenses": "تعداد هزینه‌ها",
        "total_loans": "تعداد وام‌ها",
        "avg_transaction": "میانگین تراکنش"
    },
    "en": {
        "title": "Modern Finance Manager",
        "theme": "Change Theme",
        "currency": "Currency:",
        "language": "Language:",
        "transactions": "Transactions",
        "charts": "Charts",
        "report": "Financial Report",
        "income_title": "Add Income",
        "income_placeholder": "Income Amount",
        "add_income": "Add Income",
        "expense_title": "Add Expense",
        "expense_amount_placeholder": "Expense Amount",
        "expense_category_placeholder": "Expense Category",
        "add_expense": "Add Expense",
        "loan_title": "Add Loan",
        "loan_name_placeholder": "Loan Name (Optional)",
        "loan_amount_placeholder": "Loan Amount",
        "monthly_payment_placeholder": "Monthly Payment",
        "remaining_months_placeholder": "Remaining Months",
        "add_loan": "Add Loan",
        "chart_comparison": "Overall Comparison",
        "chart_distribution": "Expense Distribution",
        "chart_financial": "Financial Status",
        "total_income": "Total Income",
        "total_expense": "Total Expense",
        "monthly_payment": "Monthly Payment",
        "balance": "Balance",
        "expense_details": "Expense Details by Category",
        "no_expense_data": "No expense data yet",
        "no_chart_data": "No data to display",
        "ok_button": "OK",
        "cancel_button": "Cancel",
        "error_amount": "Please enter a valid amount",
        "error_category": "Please enter a category",
        "error_input": "Please enter valid information",
        "success_income": "Income added successfully",
        "success_expense": "Expense added successfully",
        "success_loan": "Loan added successfully",
        "login_title": "Login",
        "signup_title": "Sign Up",
        "username": "Username:",
        "password": "Password:",
        "confirm_password": "Confirm Password:",
        "login_btn": "Login",
        "signup_btn": "Sign Up",
        "logout_btn": "Logout",
        "no_account": "Don't have an account?",
        "have_account": "Already have an account?",
        "register": "Register",
        "login": "Login",
        "current_user": "User: ",
        "welcome": "Welcome",
        "clear_monthly_btn": "Clear Last Month Data",
        "delete_loan_btn": "Delete Completed Loan",
        "confirm_clear": "Are you sure you want to clear last month's data?",
        "confirm_delete": "Are you sure you want to delete the completed loan?",
        "success_clear": "Last month data cleared successfully",
        "success_delete": "Completed loan deleted successfully",
        "no_previous_data": "No data from last month",
        "no_completed_loans": "No completed loans",
        "login_error": "Incorrect username or password",
        "signup_error": "Registration failed. Username may already exist",
        "password_mismatch": "Password and confirmation do not match",
        "signup_success": "Registration successful",
        "menu_title": "Menu",
        "change_password": "Change Password",
        "about": "About",
        "export_data": "Export Data",
        "help": "Help",
        "creators": "Creators:",
        "currency_rates": "Currency Rates",
        "refresh_rates": "Refresh Rates",
        "analysis": "Financial Analysis",
        "amount": "Amount",
        "date": "Date",
        "category": "Category",
        "name": "Name",
        "delete": "Delete",
        "edit": "Edit",
        "no_data": "No data available",
        "old_password": "Old Password:",
        "new_password": "New Password:",
        "confirm_new_password": "Confirm New Password:",
        "change": "Change",
        "password_changed": "Password changed successfully",
        "password_error": "Old password is incorrect",
        "export_success": "Data exported successfully",
        "about_title": "About",
        "about_text": "Modern Financial Management Application\nVersion 3.0\n\nAbout the Application\n\nThis application is a personal financial management software designed to help users manage their income, expenses, and financial planning more effectively.\n\nThis project is developed by Kasra Kamandi and Shayan Falah Kohan, students of Allameh Helli 5 High School, Tehran.\n\nFeatures:\n• Income and expense management\n• Loan management system\n• Interactive charts and reports\n• Smart financial analysis\n• Multi-currency support\n• Data backup system\n• Persian, English and Chinese user interface\n• Exchange rate display\n• AI assistant\n\nSupport:\nkasrakk2012@gmail.com\nshayan.kohan35@gmail.com\n\n© 2026 PyCash Team — All Rights Reserved",   "help_title": "User Guide",
        "help_text": "1. First, register or login\n2. In 'Transactions' section you can add income, expenses and loans\n3. In 'Charts' section you can view different charts\n4. In 'Financial Report' section you can see your financial summary\n5. In 'Currency Rates' section you can see daily currency rates\n6. In 'Financial Analysis' section you get smart analysis of your expenses",
        "currency_name": "Currency Name",
        "rate_to_usd": "Rate to USD",
        "last_update": "Last Update",
        "rates_updated": "Currency rates updated",
        "financial_health_score": "Financial Health Score",
        "key_statistics": "Key Statistics",
        "savings_rate": "Savings Rate",
        "avg_monthly_spend": "Average Monthly Spending",
        "recommendations": "Recommendations",
        "rec_low_savings": "Your savings rate is low. Try to save at least 20% of your income.",
        "rec_improve_spending": "Try to reduce unnecessary expenses.",
        "rec_spending_increase": "Your expenses have increased compared to last month. Be careful.",
        "status_excellent": "Excellent! Your financial health is very good.",
        "status_good": "Good. You can do even better.",
        "status_need_improvement": "Needs improvement. Review your expenses.",
        "trend": "Trend",
        "spending_trend": "Spending Trend",
        "increasing": "Increasing",
        "decreasing": "Decreasing",
        "stable": "Stable",
        "target_savings": "Savings Target",
        "current_savings": "Current Savings",
        "monthly_budget": "Monthly Budget",
        "remaining_budget": "Remaining Budget",
        "budget_exceeded": "Budget exceeded",
        "budget_on_track": "Budget on track",
        "ai_analysis": "AI Analysis",
        "ai_recommendation": "AI Recommendation",
        "export_csv": "Export CSV",
        "export_json": "Export JSON",
        "backup_now": "Backup Now",
        "restore_backup": "Restore Backup",
        "select_file": "Select File",
        "version": "Version",
        "contact": "Contact Us",
        "github": "GitHub",
        "website": "Website",
        "rate_app": "Rate App",
        "share": "Share",
        "privacy": "Privacy",
        "terms": "Terms of Use",
        "dark_mode": "Dark Mode",
        "light_mode": "Light Mode",
        "auto_mode": "Auto Mode",
        "notifications": "Notifications",
        "enable_notifications": "Enable Notifications",
        "daily_summary": "Daily Summary",
        "budget_alerts": "Budget Alerts",
        "payment_reminders": "Payment Reminders",
        "data_encryption": "Data Encryption",
        "enable_encryption": "Enable Encryption",
        "two_factor_auth": "Two-Factor Authentication",
        "enable_2fa": "Enable 2FA",
        "delete_account": "Delete Account",
        "confirm_delete_account": "Are you sure you want to delete your account? This action cannot be undone.",
        "account_deleted": "Account deleted successfully",
        "search": "Search",
        "filter": "Filter",
        "sort": "Sort",
        "sort_by_date": "Sort by Date",
        "sort_by_amount": "Sort by Amount",
        "sort_by_category": "Sort by Category",
        "filter_by_date": "Filter by Date",
        "filter_by_category": "Filter by Category",
        "filter_by_amount": "Filter by Amount",
        "all_categories": "All Categories",
        "all_dates": "All Dates",
        "custom_range": "Custom Range",
        "from_date": "From Date",
        "to_date": "To Date",
        "apply_filter": "Apply Filter",
        "clear_filter": "Clear Filter",
        "statistics": "Statistics",
        "transactions_count": "Transactions Count",
        "average_transaction": "Average Transaction",
        "largest_transaction": "Largest Transaction",
        "smallest_transaction": "Smallest Transaction",
        "most_used_category": "Most Used Category",
        "monthly_summary": "Monthly Summary",
        "weekly_summary": "Weekly Summary",
        "yearly_summary": "Yearly Summary",
        "income_vs_expense": "Income vs Expense",
        "savings_goal": "Savings Goal",
        "set_savings_goal": "Set Savings Goal",
        "goal_amount": "Goal Amount",
        "goal_date": "Goal Date",
        "current_progress": "Current Progress",
        "days_remaining": "Days Remaining",
        "goal_achieved": "Goal Achieved!",
        "behind_schedule": "Behind Schedule",
        "ahead_of_schedule": "Ahead of Schedule",
        "on_schedule": "On Schedule",
        "total_income_last_month": "Last Month Income",
        "total_expense_last_month": "Last Month Expense",
        "total_income_this_month": "This Month Income",
        "total_expense_this_month": "This Month Expense",
        "income_growth": "Income Growth",
        "expense_growth": "Expense Growth",
        "top_spending_category": "Top Spending Category",
        "budget_recommendation": "Budget Recommendation",
        "monthly_summary_analysis": "Monthly Analysis Summary",
        "currency_code": "Currency Code",
        "rate": "Rate",
        "loading": "Loading...",
        "data_cleared": "Data cleared",
        "loan_deleted": "Loan deleted",
        "income_added": "Income added",
        "expense_added": "Expense added",
        "loan_added": "Loan added",
        "optional_description": "Description (Optional)",
        "annual_interest_rate": "Annual Interest Rate (%)",
        "data_management": "Data Management",
        "data_clearing": "Data Clearing",
        "loan_management": "Loan Management",
        "logout": "Logout",
        "manage_data": "Manage Data",
        "loan_payment": "Loan Payment",
        "remaining": "Remaining",
        "completed": "Completed",
        "active": "Active",
        "inactive": "Inactive",
        "description": "Description",
        "optional": "Optional",
        "required": "Required",
        "month": "Month",
        "year": "Year",
        "week": "Week",
        "day": "Day",
        "hour": "Hour",
        "minute": "Minute",
        "second": "Second",
        "january": "January",
        "february": "February",
        "march": "March",
        "april": "April",
        "may": "May",
        "june": "June",
        "july": "July",
        "august": "August",
        "september": "September",
        "october": "October",
        "november": "November",
        "december": "December",
        "settings_saved": "Settings saved",
        "connection_error": "Connection error",
        "update_available": "Update available",
        "no_update": "No update available",
        "checking_update": "Checking for updates",
        "update": "Update",
        "skip": "Skip",
        "install": "Install",
        "later": "Later",
        "now": "Now",
        "never": "Never",
        "always": "Always",
        "sometimes": "Sometimes",
        "rarely": "Rarely",
        "often": "Often",
        "very_often": "Very often",
        "yes": "Yes",
        "no": "No",
        "confirm": "Confirm",
        "back": "Back",
        "next": "Next",
        "previous": "Previous",
        "finish": "Finish",
        "start": "Start",
        "stop": "Stop",
        "pause": "Pause",
        "resume": "Resume",
        "restart": "Restart",
        "exit": "Exit",
        "close": "Close",
        "open": "Open",
        "save": "Save",
        "load": "Load",
        "import_data": "Import",
        "export": "Export",
        "print": "Print",
        "preview": "Preview",
        "send": "Send",
        "receive": "Receive",
        "upload": "Upload",
        "download": "Download",
        "sync": "Sync",
        "refresh": "Refresh",
        "search_placeholder": "Search...",
        "filter_placeholder": "Filter...",
        "sort_placeholder": "Sort...",
        "no_results": "No results found",
        "try_again": "Try again",
        "loading_data": "Loading data",
        "processing": "Processing",
        "please_wait": "Please wait",
        "operation_completed": "Operation completed",
        "operation_failed": "Operation failed",
        "success": "Success",
        "failure": "Failure",
        "warning": "Warning",
        "info": "Info",
        "debug": "Debug",
        "error": "Error",
        "critical": "Critical",
        "fatal": "Fatal",
        "unknown": "Unknown",
        "not_available": "Not available",
        "coming_soon": "Coming soon",
        "under_development": "Under development",
        "beta": "Beta",
        "stable_version": "Stable",
        "experimental": "Experimental",
        "deprecated": "Deprecated",
        "legacy": "Legacy",
        "modern_ui": "Modern",
        "classic_ui": "Classic",
        "new_version": "New",
        "old_version": "Old",
        "current_version": "Current",
        "previous_version": "Previous version",
        "latest_version": "Latest version",
        "update_now": "Update now",
        "check_for_updates": "Check for updates",
        "auto_update": "Auto update",
        "manual_update": "Manual update",
        "checking": "Checking",
        "up_to_date": "Up to date",
        "out_of_date": "Out of date",
        "security_update": "Security update",
        "feature_update": "Feature update",
        "bug_fix": "Bug fix",
        "performance_improvement": "Performance improvement",
        "new_feature": "New feature",
        "breaking_change": "Breaking change",
        "compatibility": "Compatibility",
        "requirements": "Requirements",
        "prerequisites": "Prerequisites",
        "installation": "Installation",
        "uninstallation": "Uninstallation",
        "configuration": "Configuration",
        "customization": "Customization",
        "personalization": "Personalization",
        "optimization": "Optimization",
        "maintenance": "Maintenance",
        "troubleshooting": "Troubleshooting",
        "support": "Support",
        "documentation": "Documentation",
        "tutorial": "Tutorial",
        "guide": "Guide",
        "faq": "FAQ",
        "contact_support": "Contact support",
        "report_issue": "Report issue",
        "request_feature": "Request feature",
        "feedback": "Feedback",
        "rating": "Rating",
        "review": "Review",
        "testimonials": "Testimonials",
        "case_studies": "Case studies",
        "white_papers": "White papers",
        "blog": "Blog",
        "news": "News",
        "events": "Events",
        "webinars": "Webinars",
        "conferences": "Conferences",
        "workshops": "Workshops",
        "training": "Training",
        "certification": "Certification",
        "partnership": "Partnership",
        "affiliate": "Affiliate",
        "reseller": "Reseller",
        "distributor": "Distributor",
        "vendor": "Vendor",
        "supplier": "Supplier",
        "manufacturer": "Manufacturer",
        "developer": "Developer",
        "designer": "Designer",
        "engineer": "Engineer",
        "architect": "Architect",
        "analyst": "Analyst",
        "consultant": "Consultant",
        "specialist": "Specialist",
        "expert": "Expert",
        "professional": "Professional",
        "beginner": "Beginner",
        "intermediate": "Intermediate",
        "advanced": "Advanced",
        "master": "Master",
        "guru": "Guru",
        "ninja": "Ninja",
        "rockstar": "Rockstar",
        "wizard": "Wizard",
        "legend": "Legend",
        "icon": "Icon",
        "celebrity": "Celebrity",
        "influencer": "Influencer",
        "thought_leader": "Thought leader",
        "visionary": "Visionary",
        "innovator": "Innovator",
        "pioneer": "Pioneer",
        "trailblazer": "Trailblazer",
        "trendsetter": "Trendsetter",
        "game_changer": "Game changer",
        "disruptor": "Disruptor",
        "revolutionary": "Revolutionary",
        "evolutionary": "Evolutionary",
        "transformative": "Transformative",
        "impactful": "Impactful",
        "meaningful": "Meaningful",
        "valuable": "Valuable",
        "useful": "Useful",
        "helpful": "Helpful",
        "effective": "Effective",
        "efficient": "Efficient",
        "productive": "Productive",
        "proactive": "Proactive",
        "reactive": "Reactive",
        "interactive": "Interactive",
        "responsive": "Responsive",
        "adaptive": "Adaptive",
        "flexible": "Flexible",
        "scalable": "Scalable",
        "reliable": "Reliable",
        "dependable": "Dependable",
        "trustworthy": "Trustworthy",
        "secure": "Secure",
        "safe": "Safe",
        "protected": "Protected",
        "private": "Private",
        "confidential": "Confidential",
        "secret": "Secret",
        "hidden": "Hidden",
        "visible": "Visible",
        "transparent": "Transparent",
        "clear": "Clear",
        "obvious": "Obvious",
        "apparent": "Apparent",
        "evident": "Evident",
        "manifest": "Manifest",
        "noticeable": "Noticeable",
        "remarkable": "Remarkable",
        "significant": "Significant",
        "important": "Important",
        "crucial": "Crucial",
        "critical": "Critical",
        "vital": "Vital",
        "essential": "Essential",
        "necessary": "Necessary",
        "required": "Required",
        "mandatory": "Mandatory",
        "optional": "Optional",
        "extra": "Extra",
        "additional": "Additional",
        "supplementary": "Supplementary",
        "complementary": "Complementary",
        "alternative": "Alternative",
        "substitute": "Substitute",
        "replacement": "Replacement",
        "backup": "Backup",
        "redundant": "Redundant",
        "duplicate": "Duplicate",
        "copy": "Copy",
        "original": "Original",
        "genuine": "Genuine",
        "authentic": "Authentic",
        "real": "Real",
        "true": "True",
        "false": "False",
        "fake": "Fake",
        "counterfeit": "Counterfeit",
        "fraudulent": "Fraudulent",
        "illegal": "Illegal",
        "legal": "Legal",
        "legitimate": "Legitimate",
        "valid": "Valid",
        "invalid": "Invalid",
        "expired": "Expired",
        "active_status": "Active",
        "inactive_status": "Inactive",
        "enabled": "Enabled",
        "disabled": "Disabled",
        "on": "On",
        "off": "Off",
        "connected": "Connected",
        "disconnected": "Disconnected",
        "online": "Online",
        "offline": "Offline",
        "available": "Available",
        "unavailable": "Unavailable",
        "busy": "Busy",
        "idle": "Idle",
        "working": "Working",
        "broken": "Broken",
        "fixed": "Fixed",
        "repaired": "Repaired",
        "damaged": "Damaged",
        "undamaged": "Undamaged",
        "new_item": "New",
        "used_item": "Used",
        "old_item": "Old",
        "ancient": "Ancient",
        "contemporary": "Contemporary",
        "present": "Present",
        "past": "Past",
        "future": "Future",
        "today": "Today",
        "yesterday": "Yesterday",
        "tomorrow": "Tomorrow",
        "now": "Now",
        "later": "Later",
        "soon": "Soon",
        "eventually": "Eventually",
        "never": "Never",
        "always": "Always",
        "forever": "Forever",
        "temporarily": "Temporarily",
        "permanently": "Permanently",
        "briefly": "Briefly",
        "quickly": "Quickly",
        "slowly": "Slowly",
        "gradually": "Gradually",
        "suddenly": "Suddenly",
        "immediately": "Immediately",
        "instantly": "Instantly",
        "shortly": "Shortly",
        "momentarily": "Momentarily",
        "provisionally": "Provisionally",
        "conditionally": "Conditionally",
        "unconditionally": "Unconditionally",
        "absolutely": "Absolutely",
        "completely": "Completely",
        "totally": "Totally",
        "entirely": "Entirely",
        "wholly": "Wholly",
        "fully": "Fully",
        "partially": "Partially",
        "partly": "Partly",
        "mostly": "Mostly",
        "mainly": "Mainly",
        "chiefly": "Chiefly",
        "primarily": "Primarily",
        "essentially": "Essentially",
        "basically": "Basically",
        "fundamentally": "Fundamentally",
        "radically": "Radically",
        "drastically": "Drastically",
        "severely": "Severely",
        "extremely": "Extremely",
        "highly": "Highly",
        "very": "Very",
        "quite": "Quite",
        "rather": "Rather",
        "fairly": "Fairly",
        "somewhat": "Somewhat",
        "slightly": "Slightly",
        "a_bit": "A bit",
        "a_little": "A little",
        "a_lot": "A lot",
        "much": "Much",
        "many": "Many",
        "few": "Few",
        "several": "Several",
        "some": "Some",
        "any": "Any",
        "all": "All",
        "every": "Every",
        "each": "Each",
        "both": "Both",
        "either": "Either",
        "neither": "Neither",
        "none": "None",
        "no_one": "No one",
        "nothing": "Nothing",
        "anything": "Anything",
        "everything": "Everything",
        "something": "Something",
        "someone": "Someone",
        "everyone": "Everyone",
        "anyone": "Anyone",
        "nobody": "Nobody",
        "somebody": "Somebody",
        "everybody": "Everybody",
        "anybody": "Anybody",
        "where": "Where",
        "when": "When",
        "why": "Why",
        "how": "How",
        "what": "What",
        "which": "Which",
        "who": "Who",
        "whom": "Whom",
        "whose": "Whose",
        "wherever": "Wherever",
        "whenever": "Whenever",
        "whyever": "Whyever",
        "however": "However",
        "whatever": "Whatever",
        "whichever": "Whichever",
        "whoever": "Whoever",
        "whomever": "Whomever",
        "whosever": "Whosever",
        "personality_title": "Financial Personality",
        "personality_risk_taker": "Risk Taker",
        "personality_risk_taker_desc": "You take high risks in your spending and may seek high returns. Better to maintain balance.",
        "personality_saver": "Saver",
        "personality_saver_desc": "Your financial personality is cautious and future-oriented. You save well, but don't forget today's joys.",
        "personality_investor": "Investor",
        "personality_investor_desc": "You seek capital growth and prefer to put your money to work. With proper planning, you can succeed.",
        "personality_balanced": "Balanced",
        "personality_balanced_desc": "You have a balanced financial personality. You care about savings and enjoy life. Excellent!",
        "personality_big_spender": "Big Spender",
        "personality_big_spender_desc": "You tend to spend a lot and may have little savings. Try to reduce unnecessary expenses.",
        "goal_title": "Financial Goal",
        "goal_subject": "Goal Subject",
        "set_goal": "Set Goal",
        "goal_progress": "Goal Progress",
        "goal_achieved": "Congratulations! You've reached your financial goal!",
        "goal_percent": "Progress Percentage",
        "goal_remaining": "Remaining to Goal",
        "clock_format": "%H:%M:%S %Y/%m/%d",
        "save_prompt_title": "Save Data",
        "save_prompt_message": "There are unsaved entries. Do you want to save them before exiting?",
        "save_and_exit": "Save and Exit",
        "exit_without_save": "Exit without Saving",
        "unsaved_entries": "Unsaved entries:",
        "sidebar_toggle": "Toggle Sidebar",
        "goal": "Financial Goal",
        "personality": "Personality",
        "transactions_list": "Transactions List",
        "type": "Type",
        "actions": "Actions",
        "income": "Income",
        "expense": "Expense",
        "loan": "Loan",
        "total_transactions": "Total Transactions",
        "total_incomes": "Total Incomes",
        "total_expenses": "Total Expenses",
        "total_loans": "Total Loans",
        "avg_transaction": "Average Transaction",
        "ai_assistant": "AI Assistant",
        "ai_chat_placeholder": "Ask me anything about your finances...",
        "ai_send": "Send",
        "ai_analyze_btn": "📊 Analyze My Transactions",
        "ai_analyzing": "Analyzing your financial data...",
        "ai_error": "Connection failed. Please try again.",
        "ai_no_transactions": "No transaction data found to analyze.",
        "ai_thinking": "AI is thinking...",
        "ai_greeting": "Hello! I'm your personal financial AI assistant.\n\nAsk me anything about budgeting, savings, or click the button below to get a full AI analysis of all your transactions.",
        "ai_clear": "Clear Chat"
    },
    "zh": {
        "title": "现代财务管理",
        "theme": "切换主题",
        "currency": "货币:",
        "language": "语言:",
        "transactions": "交易",
        "charts": "图表",
        "report": "财务报告",
        "income_title": "添加收入",
        "income_placeholder": "收入金额",
        "add_income": "添加收入",
        "expense_title": "添加支出",
        "expense_amount_placeholder": "支出金额",
        "expense_category_placeholder": "支出类别",
        "add_expense": "添加支出",
        "loan_title": "添加贷款",
        "loan_name_placeholder": "贷款名称（可选）",
        "loan_amount_placeholder": "贷款金额",
        "monthly_payment_placeholder": "每月还款额",
        "remaining_months_placeholder": "剩余月数",
        "add_loan": "添加贷款",
        "chart_comparison": "总体对比",
        "chart_distribution": "支出分布",
        "chart_financial": "财务状况",
        "total_income": "总收入",
        "total_expense": "总支出",
        "monthly_payment": "每月还款额",
        "balance": "余额",
        "expense_details": "按类别划分的支出明细",
        "no_expense_data": "暂无支出数据",
        "no_chart_data": "没有可显示的数据",
        "ok_button": "确定",
        "cancel_button": "取消",
        "error_amount": "请输入有效金额",
        "error_category": "请输入类别",
        "error_input": "请输入有效信息",
        "success_income": "收入添加成功",
        "success_expense": "支出添加成功",
        "success_loan": "贷款添加成功",
        "login_title": "登录",
        "signup_title": "注册",
        "username": "用户名:",
        "password": "密码:",
        "confirm_password": "确认密码:",
        "login_btn": "登录",
        "signup_btn": "注册",
        "logout_btn": "退出登录",
        "no_account": "还没有账户？",
        "have_account": "已经有账户？",
        "register": "注册",
        "login": "登录",
        "current_user": "用户：",
        "welcome": "欢迎",
        "clear_monthly_btn": "清除上月数据",
        "delete_loan_btn": "删除已还清贷款",
        "confirm_clear": "确定要清除上个月的数据吗？",
        "confirm_delete": "确定要删除已还清的贷款吗？",
        "success_clear": "上月数据已成功清除",
        "success_delete": "已还清的贷款已成功删除",
        "no_previous_data": "没有上个月的数据",
        "no_completed_loans": "没有已还清的贷款",
        "login_error": "用户名或密码错误",
        "signup_error": "注册失败，用户名可能已存在",
        "password_mismatch": "密码和确认密码不匹配",
        "signup_success": "注册成功",
        "menu_title": "菜单",
        "change_password": "修改密码",
        "about": "关于",
        "export_data": "导出数据",
        "help": "帮助",
        "creators": "开发者:",
        "currency_rates": "汇率",
        "refresh_rates": "刷新汇率",
        "analysis": "财务分析",
        "amount": "金额",
        "date": "日期",
        "category": "类别",
        "name": "名称",
        "delete": "删除",
        "edit": "编辑",
        "no_data": "暂无数据",
        "old_password": "旧密码:",
        "new_password": "新密码:",
        "confirm_new_password": "确认新密码:",
        "change": "更改",
        "password_changed": "密码修改成功",
        "password_error": "旧密码不正确",
        "export_success": "数据导出成功",
        "about_title": "关于",
        "about_text": "现代财务管理应用程序\nVersion 3.0\n\n关于本应用\n\n本应用是一款个人财务管理软件，旨在帮助用户更有效地管理收入、支出和财务规划。\n\n本项目由德黑兰阿拉梅赫·赫利第五中学学生 Kasra Kamandi 和 Shayan Falah Kohan 开发。\n\n功能特色：\n• 收支管理\n• 贷款管理系统\n• 交互式图表与报告\n• 智能财务分析\n• 多货币支持\n• 数据备份系统\n• 波斯语、英语和中文用户界面\n• 汇率显示\n• AI 智能助手\n\n支持：\nkasrakk2012@gmail.com\nshayan.kohan35@gmail.com\n\n© 2026 PyCash Team — All Rights Reserved",
        "help_title": "使用指南",
        "help_text": "1. 首先注册或登录账户\n2. 在“交易”页面中可以添加收入、支出和贷款\n3. 在“图表”页面中可以查看各类图表\n4. 在“财务报告”页面中可以查看您的财务摘要\n5. 在“汇率”页面中可以查看每日汇率\n6. 在“财务分析”页面中可以获取智能支出分析",
        "currency_name": "货币名称",
        "rate_to_usd": "对美元汇率",
        "last_update": "最后更新",
        "rates_updated": "汇率已更新",
        "financial_health_score": "财务健康评分",
        "key_statistics": "关键统计数据",
        "savings_rate": "储蓄率",
        "avg_monthly_spend": "月均支出",
        "recommendations": "建议",
        "rec_low_savings": "您的储蓄率较低，请尽量至少储蓄收入的20%。",
        "rec_improve_spending": "请尝试减少不必要的支出。",
        "rec_spending_increase": "您的支出较上月有所增加，请注意。",
        "status_excellent": "太棒了！您的财务状况非常好。",
        "status_good": "良好，您还可以做得更好。",
        "status_need_improvement": "需要改善，请检查您的支出。",
        "trend": "趋势",
        "spending_trend": "支出趋势",
        "increasing": "上升",
        "decreasing": "下降",
        "stable": "稳定",
        "target_savings": "储蓄目标",
        "current_savings": "当前储蓄",
        "monthly_budget": "月度预算",
        "remaining_budget": "剩余预算",
        "budget_exceeded": "预算超支",
        "budget_on_track": "预算正常",
        "ai_analysis": "AI 分析",
        "ai_recommendation": "AI 建议",
        "export_csv": "导出 CSV",
        "export_json": "导出 JSON",
        "backup_now": "立即备份",
        "restore_backup": "恢复备份",
        "select_file": "选择文件",
        "version": "版本",
        "contact": "联系我们",
        "github": "GitHub",
        "website": "网站",
        "rate_app": "给应用评分",
        "share": "分享",
        "privacy": "隐私",
        "terms": "使用条款",
        "dark_mode": "深色模式",
        "light_mode": "浅色模式",
        "auto_mode": "自动模式",
        "notifications": "通知",
        "enable_notifications": "启用通知",
        "daily_summary": "每日摘要",
        "budget_alerts": "预算提醒",
        "payment_reminders": "还款提醒",
        "data_encryption": "数据加密",
        "enable_encryption": "启用加密",
        "two_factor_auth": "双重身份验证",
        "enable_2fa": "启用双重验证",
        "delete_account": "删除账户",
        "confirm_delete_account": "确定要删除您的账户吗？此操作无法撤销。",
        "account_deleted": "账户已成功删除",
        "search": "搜索",
        "filter": "筛选",
        "sort": "排序",
        "sort_by_date": "按日期排序",
        "sort_by_amount": "按金额排序",
        "sort_by_category": "按类别排序",
        "filter_by_date": "按日期筛选",
        "filter_by_category": "按类别筛选",
        "filter_by_amount": "按金额筛选",
        "all_categories": "所有类别",
        "all_dates": "所有日期",
        "custom_range": "自定义范围",
        "from_date": "起始日期",
        "to_date": "结束日期",
        "apply_filter": "应用筛选",
        "clear_filter": "清除筛选",
        "statistics": "统计数据",
        "transactions_count": "交易数量",
        "average_transaction": "平均交易额",
        "largest_transaction": "最大交易额",
        "smallest_transaction": "最小交易额",
        "most_used_category": "最常用类别",
        "monthly_summary": "月度摘要",
        "weekly_summary": "周摘要",
        "yearly_summary": "年度摘要",
        "income_vs_expense": "收入与支出对比",
        "savings_goal": "储蓄目标",
        "set_savings_goal": "设定储蓄目标",
        "goal_amount": "目标金额",
        "goal_date": "目标日期",
        "current_progress": "当前进度",
        "days_remaining": "剩余天数",
        "goal_achieved": "恭喜！您已实现财务目标！",
        "behind_schedule": "落后于计划",
        "ahead_of_schedule": "领先于计划",
        "on_schedule": "按计划进行",
        "total_income_last_month": "上月收入",
        "total_expense_last_month": "上月支出",
        "total_income_this_month": "本月收入",
        "total_expense_this_month": "本月支出",
        "income_growth": "收入增长",
        "expense_growth": "支出增长",
        "top_spending_category": "最高支出类别",
        "budget_recommendation": "预算建议",
        "monthly_summary_analysis": "月度分析摘要",
        "currency_code": "货币代码",
        "rate": "汇率",
        "loading": "加载中...",
        "data_cleared": "数据已清除",
        "loan_deleted": "贷款已删除",
        "income_added": "收入已添加",
        "expense_added": "支出已添加",
        "loan_added": "贷款已添加",
        "optional_description": "描述（可选）",
        "annual_interest_rate": "年利率（%）",
        "data_management": "数据管理",
        "data_clearing": "数据清除",
        "loan_management": "贷款管理",
        "logout": "退出登录",
        "manage_data": "管理数据",
        "loan_payment": "贷款还款",
        "remaining": "剩余",
        "completed": "已完成",
        "active": "进行中",
        "inactive": "未激活",
        "description": "描述",
        "optional": "可选",
        "required": "必填",
        "month": "月",
        "year": "年",
        "week": "周",
        "day": "日",
        "hour": "小时",
        "minute": "分钟",
        "second": "秒",
        "january": "一月",
        "february": "二月",
        "march": "三月",
        "april": "四月",
        "may": "五月",
        "june": "六月",
        "july": "七月",
        "august": "八月",
        "september": "九月",
        "october": "十月",
        "november": "十一月",
        "december": "十二月",
        "settings_saved": "设置已保存",
        "connection_error": "连接错误",
        "update_available": "有可用更新",
        "no_update": "没有可用更新",
        "checking_update": "正在检查更新",
        "update": "更新",
        "skip": "跳过",
        "install": "安装",
        "later": "稍后",
        "now": "现在",
        "never": "从不",
        "always": "总是",
        "sometimes": "有时",
        "rarely": "很少",
        "often": "经常",
        "very_often": "非常频繁",
        "yes": "是",
        "no": "否",
        "confirm": "确认",
        "back": "返回",
        "next": "下一步",
        "previous": "上一步",
        "finish": "完成",
        "start": "开始",
        "stop": "停止",
        "pause": "暂停",
        "resume": "继续",
        "restart": "重启",
        "exit": "退出",
        "close": "关闭",
        "open": "打开",
        "save": "保存",
        "load": "加载",
        "import_data": "导入",
        "export": "导出",
        "print": "打印",
        "preview": "预览",
        "send": "发送",
        "receive": "接收",
        "upload": "上传",
        "download": "下载",
        "sync": "同步",
        "refresh": "刷新",
        "search_placeholder": "搜索...",
        "filter_placeholder": "筛选...",
        "sort_placeholder": "排序...",
        "no_results": "未找到结果",
        "try_again": "重试",
        "loading_data": "正在加载数据",
        "processing": "处理中",
        "please_wait": "请稍候",
        "operation_completed": "操作已完成",
        "operation_failed": "操作失败",
        "success": "成功",
        "failure": "失败",
        "warning": "警告",
        "info": "信息",
        "debug": "调试",
        "error": "错误",
        "critical": "严重",
        "fatal": "致命",
        "unknown": "未知",
        "not_available": "不可用",
        "coming_soon": "即将推出",
        "under_development": "开发中",
        "beta": "测试版",
        "stable_version": "稳定版",
        "experimental": "实验性",
        "deprecated": "已弃用",
        "legacy": "旧版",
        "modern_ui": "现代",
        "classic_ui": "经典",
        "new_version": "新",
        "old_version": "旧",
        "current_version": "当前",
        "previous_version": "上一版本",
        "latest_version": "最新版本",
        "update_now": "立即更新",
        "check_for_updates": "检查更新",
        "auto_update": "自动更新",
        "manual_update": "手动更新",
        "checking": "检查中",
        "up_to_date": "已是最新",
        "out_of_date": "已过期",
        "security_update": "安全更新",
        "feature_update": "功能更新",
        "bug_fix": "错误修复",
        "performance_improvement": "性能改进",
        "new_feature": "新功能",
        "breaking_change": "重大变更",
        "compatibility": "兼容性",
        "requirements": "要求",
        "prerequisites": "先决条件",
        "installation": "安装",
        "uninstallation": "卸载",
        "configuration": "配置",
        "customization": "自定义",
        "personalization": "个性化",
        "optimization": "优化",
        "maintenance": "维护",
        "troubleshooting": "故障排除",
        "support": "支持",
        "documentation": "文档",
        "tutorial": "教程",
        "guide": "指南",
        "faq": "常见问题",
        "contact_support": "联系支持",
        "report_issue": "报告问题",
        "request_feature": "请求新功能",
        "feedback": "反馈",
        "rating": "评分",
        "review": "评价",
        "testimonials": "用户评价",
        "case_studies": "案例研究",
        "white_papers": "白皮书",
        "blog": "博客",
        "news": "新闻",
        "events": "活动",
        "webinars": "网络研讨会",
        "conferences": "会议",
        "workshops": "工作坊",
        "training": "培训",
        "certification": "认证",
        "partnership": "合作伙伴关系",
        "affiliate": "联盟",
        "reseller": "经销商",
        "distributor": "分销商",
        "vendor": "供应商",
        "supplier": "供货商",
        "manufacturer": "制造商",
        "developer": "开发者",
        "designer": "设计师",
        "engineer": "工程师",
        "architect": "架构师",
        "analyst": "分析师",
        "consultant": "顾问",
        "specialist": "专家",
        "expert": "专家",
        "professional": "专业人士",
        "beginner": "初学者",
        "intermediate": "中级",
        "advanced": "高级",
        "master": "大师",
        "guru": "宗师",
        "ninja": "忍者",
        "rockstar": "摇滚明星",
        "wizard": "向导",
        "legend": "传奇",
        "icon": "偶像",
        "celebrity": "名人",
        "influencer": "网红",
        "thought_leader": "思想领袖",
        "visionary": "远见者",
        "innovator": "创新者",
        "pioneer": "先驱",
        "trailblazer": "开拓者",
        "trendsetter": "潮流引领者",
        "game_changer": "改变格局者",
        "disruptor": "颠覆者",
        "revolutionary": "革命性的",
        "evolutionary": "渐进演化的",
        "transformative": "变革性的",
        "impactful": "有影响力的",
        "meaningful": "有意义的",
        "valuable": "有价值的",
        "useful": "有用的",
        "helpful": "有帮助的",
        "effective": "有效的",
        "efficient": "高效的",
        "productive": "高产的",
        "proactive": "主动的",
        "reactive": "被动的",
        "interactive": "互动的",
        "responsive": "响应迅速的",
        "adaptive": "适应性强的",
        "flexible": "灵活的",
        "scalable": "可扩展的",
        "reliable": "可靠的",
        "dependable": "值得信赖的",
        "trustworthy": "可信的",
        "secure": "安全的",
        "safe": "安全的",
        "protected": "受保护的",
        "private": "私密的",
        "confidential": "机密的",
        "secret": "秘密的",
        "hidden": "隐藏的",
        "visible": "可见的",
        "transparent": "透明的",
        "clear": "清晰的",
        "obvious": "明显的",
        "apparent": "显而易见的",
        "evident": "明显的",
        "manifest": "显现的",
        "noticeable": "显著的",
        "remarkable": "卓越的",
        "significant": "重大的",
        "important": "重要的",
        "crucial": "关键的",
        "vital": "至关重要的",
        "essential": "必不可少的",
        "necessary": "必要的",
        "mandatory": "强制的",
        "extra": "额外的",
        "additional": "附加的",
        "supplementary": "补充的",
        "complementary": "互补的",
        "alternative": "替代的",
        "substitute": "替代品",
        "replacement": "替换",
        "backup": "备份",
        "redundant": "冗余的",
        "duplicate": "重复的",
        "copy": "复制",
        "original": "原始的",
        "genuine": "真正的",
        "authentic": "正宗的",
        "real": "真实的",
        "true": "真",
        "false": "假",
        "fake": "假的",
        "counterfeit": "伪造的",
        "fraudulent": "欺诈的",
        "illegal": "非法的",
        "legal": "合法的",
        "legitimate": "合法的",
        "valid": "有效的",
        "invalid": "无效的",
        "expired": "已过期",
        "active_status": "活跃",
        "inactive_status": "不活跃",
        "enabled": "已启用",
        "disabled": "已禁用",
        "on": "开",
        "off": "关",
        "connected": "已连接",
        "disconnected": "已断开",
        "online": "在线",
        "offline": "离线",
        "available": "可用",
        "unavailable": "不可用",
        "busy": "忙碌",
        "idle": "空闲",
        "working": "正常工作",
        "broken": "已损坏",
        "fixed": "已修复",
        "repaired": "已修复",
        "damaged": "已损坏",
        "undamaged": "未损坏",
        "new_item": "全新",
        "used_item": "二手",
        "old_item": "旧",
        "ancient": "古老的",
        "contemporary": "当代的",
        "present": "现在",
        "past": "过去",
        "future": "未来",
        "today": "今天",
        "yesterday": "昨天",
        "tomorrow": "明天",
        "soon": "很快",
        "eventually": "最终",
        "forever": "永远",
        "temporarily": "暂时地",
        "permanently": "永久地",
        "briefly": "简要地",
        "quickly": "快速地",
        "slowly": "缓慢地",
        "gradually": "逐渐地",
        "suddenly": "突然地",
        "immediately": "立即",
        "instantly": "瞬间",
        "shortly": "不久",
        "momentarily": "片刻间",
        "provisionally": "暂定地",
        "conditionally": "有条件地",
        "unconditionally": "无条件地",
        "absolutely": "绝对地",
        "completely": "完全地",
        "totally": "彻底地",
        "entirely": "完全地",
        "wholly": "完全地",
        "fully": "充分地",
        "partially": "部分地",
        "partly": "部分地",
        "mostly": "大多数",
        "mainly": "主要地",
        "chiefly": "主要地",
        "primarily": "主要地",
        "essentially": "本质上",
        "basically": "基本上",
        "fundamentally": "从根本上",
        "radically": "彻底地",
        "drastically": "大幅地",
        "severely": "严重地",
        "extremely": "极其",
        "highly": "高度",
        "very": "非常",
        "quite": "相当",
        "rather": "相当",
        "fairly": "相当",
        "somewhat": "有点",
        "slightly": "稍微",
        "a_bit": "一点",
        "a_little": "一点",
        "a_lot": "很多",
        "much": "许多",
        "many": "许多",
        "few": "少数",
        "several": "几个",
        "some": "一些",
        "any": "任何",
        "all": "全部",
        "every": "每个",
        "each": "每个",
        "both": "两者",
        "either": "任一",
        "neither": "两者都不",
        "none": "没有",
        "no_one": "没有人",
        "nothing": "没有什么",
        "anything": "任何事物",
        "everything": "一切",
        "something": "某事",
        "someone": "某人",
        "everyone": "每个人",
        "anyone": "任何人",
        "nobody": "没有人",
        "somebody": "某人",
        "everybody": "每个人",
        "anybody": "任何人",
        "where": "哪里",
        "when": "何时",
        "why": "为什么",
        "how": "如何",
        "what": "什么",
        "which": "哪个",
        "who": "谁",
        "whom": "谁",
        "whose": "谁的",
        "wherever": "无论哪里",
        "whenever": "无论何时",
        "whyever": "究竟为何",
        "however": "然而",
        "whatever": "无论什么",
        "whichever": "无论哪个",
        "whoever": "无论谁",
        "whomever": "无论是谁",
        "whosever": "无论是谁的",
        "personality_title": "财务人格",
        "personality_risk_taker": "风险偏好者",
        "personality_risk_taker_desc": "您在支出上承担较高风险，可能追求高回报。最好保持平衡。",
        "personality_saver": "储蓄者",
        "personality_saver_desc": "您的财务性格谨慎且着眼未来，储蓄情况良好，但也别忘了享受当下。",
        "personality_investor": "投资者",
        "personality_investor_desc": "您追求资本增值，倾向于让资金发挥作用。合理规划将助您成功。",
        "personality_balanced": "平衡型",
        "personality_balanced_desc": "您的财务性格十分平衡，既重视储蓄又享受生活，非常出色！",
        "personality_big_spender": "高消费者",
        "personality_big_spender_desc": "您的消费倾向较高，储蓄可能较少，请尝试减少不必要的支出。",
        "goal_title": "财务目标",
        "goal_subject": "目标主题",
        "set_goal": "设定目标",
        "goal_progress": "目标进度",
        "goal_percent": "完成百分比",
        "goal_remaining": "距目标还差",
        "clock_format": "%Y年%m月%d日 %H:%M:%S",
        "save_prompt_title": "保存数据",
        "save_prompt_message": "您有尚未保存的记录，是否要在退出前保存？",
        "save_and_exit": "保存并退出",
        "exit_without_save": "不保存退出",
        "unsaved_entries": "未保存的记录：",
        "sidebar_toggle": "切换侧边栏",
        "goal": "财务目标",
        "personality": "财务人格",
        "transactions_list": "交易列表",
        "type": "类型",
        "actions": "操作",
        "income": "收入",
        "expense": "支出",
        "loan": "贷款",
        "total_transactions": "总交易数",
        "total_incomes": "收入笔数",
        "total_expenses": "支出笔数",
        "total_loans": "贷款笔数",
        "avg_transaction": "平均交易额",
        "ai_assistant": "AI 助手",
        "ai_chat_placeholder": "有关财务的任何问题都可以问我...",
        "ai_send": "发送",
        "ai_analyze_btn": "📊 分析我的交易",
        "ai_analyzing": "正在分析您的财务数据...",
        "ai_error": "连接失败，请重试。",
        "ai_no_transactions": "未找到可分析的交易数据。",
        "ai_thinking": "AI 正在思考...",
        "ai_greeting": "你好！我是您的专属财务 AI 助手。\n\n您可以问我任何关于预算和储蓄的问题，或点击下方按钮获取对所有交易的完整 AI 分析。",
        "ai_clear": "清空聊天",
    }
}

# ---- Auto fallback for missing translation keys ----
_required_ai_keys = {
    "ai_assistant": {"fa": "دستیار هوش مصنوعی", "en": "AI Assistant", "zh": "AI 助手"},
    "ai_chat_placeholder": {"fa": "سوالت را بپرس...", "en": "Ask me anything about your finances...", "zh": "有关财务的任何问题都可以问我..."},
    "ai_send": {"fa": "ارسال", "en": "Send", "zh": "发送"},
    "ai_analyze_btn": {"fa": "📊 تحلیل تراکنش‌ها", "en": "📊 Analyze My Transactions", "zh": "📊 分析我的交易"},
    "ai_analyzing": {"fa": "در حال تحلیل داده‌های مالی...", "en": "Analyzing your financial data...", "zh": "正在分析您的财务数据..."},
    "ai_error": {"fa": "خطا در اتصال. دوباره تلاش کنید.", "en": "Connection failed. Please try again.", "zh": "连接失败，请重试。"},
    "ai_no_transactions": {"fa": "تراکنشی برای تحلیل پیدا نشد.", "en": "No transaction data found to analyze.", "zh": "未找到可分析的交易数据。"},
    "ai_thinking": {"fa": "هوش مصنوعی در حال فکر کردن...", "en": "AI is thinking...", "zh": "AI 正在思考..."},
    "ai_greeting": {"fa": "سلام! من دستیار مالی هوشمند شما هستم.", "en": "Hello! I'm your personal financial AI assistant.", "zh": "你好！我是您的专属财务 AI 助手。"},
    "ai_clear": {"fa": "پاک کردن چت", "en": "Clear Chat", "zh": "清空聊天"}
}

for _k, _v in _required_ai_keys.items():
    TEXTS.setdefault("fa", {}).setdefault(_k, _v["fa"])
    TEXTS.setdefault("en", {}).setdefault(_k, _v["en"])
    TEXTS.setdefault("zh", {}).setdefault(_k, _v["zh"])
# ---- End translation fallback patch ----
_required_ai_keys = {
    "ai_assistant": {"fa": "دستیار هوش مصنوعی", "en": "AI Assistant", "zh": "AI 助手"},
    "ai_chat_placeholder": {"fa": "سوال خود را بپرسید...", "en": "Ask me anything about your finances...", "zh": "有关财务的任何问题都可以问我..."},
    "ai_send": {"fa": "ارسال", "en": "Send", "zh": "发送"},
    "ai_analyze_btn": {"fa": "📊 تحلیل تراکنش‌ها", "en": "📊 Analyze My Transactions", "zh": "📊 分析我的交易"},
    "ai_analyzing": {"fa": "در حال تحلیل داده‌های مالی...", "en": "Analyzing your financial data...", "zh": "正在分析您的财务数据..."},
    "ai_error": {"fa": "خطا در اتصال. دوباره تلاش کنید.", "en": "Connection failed. Please try again.", "zh": "连接失败，请重试。"},
    "ai_no_transactions": {"fa": "تراکنشی برای تحلیل پیدا نشد.", "en": "No transaction data found to analyze.", "zh": "未找到可分析的交易数据。"},
    "ai_thinking": {"fa": "هوش مصنوعی در حال فکر کردن...", "en": "AI is thinking...", "zh": "AI 正在思考..."},
    "ai_greeting": {"fa": "سلام! من دستیار مالی هوشمند شما هستم.", "en": "Hello! I'm your personal financial AI assistant.", "zh": "你好！我是您的专属财务 AI 助手。"},
    "ai_clear": {"fa": "پاک کردن چت", "en": "Clear Chat", "zh": "清空聊天"}
}

# Add missing keys to TEXTS dictionary
for _k, _v in _required_ai_keys.items():
    TEXTS.setdefault("fa", {}).setdefault(_k, _v["fa"])
    TEXTS.setdefault("en", {}).setdefault(_k, _v["en"])
    TEXTS.setdefault("zh", {}).setdefault(_k, _v["zh"])

# ---------------------------- DATABASE MANAGER ----------------------------
class DatabaseManager:
    """
    Manages all file-based database operations for users, incomes, expenses, loans, and goals.
    Uses pipe-delimited text files for persistent storage.
    """
    
    def __init__(self):
        """Initialize database manager and create necessary files if they don't exist."""
        base_dir = os.path.dirname(os.path.abspath(__file__))
        self.users_file = os.path.join(base_dir, "users.txt")
        self.incomes_file = os.path.join(base_dir, "incomes.txt")
        self.expenses_file = os.path.join(base_dir, "expenses.txt")
        self.loans_file = os.path.join(base_dir, "loans.txt")
        self.goals_file = os.path.join(base_dir, "goals.txt")
        self.init_files()
    
    def init_files(self):
        """Create data files with headers if they don't exist."""
        files = [
            (self.users_file, "id|username|password_hash|created_at|last_login\n"),
            (self.incomes_file, "id|user_id|amount|description|date\n"),
            (self.expenses_file, "id|user_id|amount|category|description|date\n"),
            (self.loans_file, "id|user_id|name|amount|monthly_payment|remaining_months|interest_rate|start_date|end_date|status\n"),
            (self.goals_file, "id|user_id|subject|target_amount|achieved|created_at\n")
        ]
        for file_path, header in files:
            if not os.path.exists(file_path):
                with open(file_path, 'w', encoding='utf-8') as f:
                    f.write(header)
    
    def get_next_id(self, file_path):
        """Get the next available ID for a new record in the specified file."""
        try:
            with open(file_path, 'r', encoding='utf-8') as f:
                lines = f.readlines()
                if len(lines) <= 1:
                    return 1
                last_line = lines[-1].strip()
                if last_line:
                    return int(last_line.split('|')[0]) + 1
                return 1
        except:
            return 1
    
    @staticmethod
    def hash_password(pw):
        """Hash a password using SHA-256."""
        return hashlib.sha256(pw.encode()).hexdigest()
    
    def create_user(self, username, password):
        """
        Create a new user account.
        
        Args:
            username: Unique username
            password: Plain text password (will be hashed)
        
        Returns:
            user_id if successful, None if username already exists
        """
        # Check if username already exists
        with open(self.users_file, 'r', encoding='utf-8') as f:
            lines = f.readlines()
            for line in lines[1:]:
                parts = line.strip().split('|')
                if len(parts) >= 2 and parts[1] == username:
                    return None
        
        # Create new user
        user_id = self.get_next_id(self.users_file)
        created_at = datetime.now().strftime("%Y-%m-%d %H:%M:%S")
        with open(self.users_file, 'a', encoding='utf-8') as f:
            f.write(f"{user_id}|{username}|{self.hash_password(password)}|{created_at}|{created_at}\n")
        return user_id
    
    def authenticate_user(self, username, password):
        """
        Authenticate a user.
        
        Returns:
            user_id if credentials are valid, None otherwise
        """
        with open(self.users_file, 'r', encoding='utf-8') as f:
            lines = f.readlines()
            for line in lines[1:]:
                parts = line.strip().split('|')
                if len(parts) >= 3 and parts[1] == username and parts[2] == self.hash_password(password):
                    return int(parts[0])
        return None
    
    def update_password(self, user_id, old_pw, new_pw):
        """Change user's password after verifying old password."""
        users = []
        found = False
        with open(self.users_file, 'r', encoding='utf-8') as f:
            lines = f.readlines()
            header = lines[0]
            users.append(header)
            for line in lines[1:]:
                parts = line.strip().split('|')
                if len(parts) >= 3 and int(parts[0]) == user_id:
                    if parts[2] == self.hash_password(old_pw):
                        parts[2] = self.hash_password(new_pw)
                        found = True
                users.append('|'.join(parts) + '\n')
        
        if found:
            with open(self.users_file, 'w', encoding='utf-8') as f:
                f.writelines(users)
            return True
        return False
    
    def add_income(self, user_id, amount, description=""):
        """Add an income record for a user."""
        inc_id = self.get_next_id(self.incomes_file)
        date = datetime.now().strftime("%Y-%m-%d")
        with open(self.incomes_file, 'a', encoding='utf-8') as f:
            f.write(f"{inc_id}|{user_id}|{amount}|{description}|{date}\n")
        return inc_id
    
    def add_expense(self, user_id, amount, category, description=""):
        """Add an expense record for a user."""
        exp_id = self.get_next_id(self.expenses_file)
        date = datetime.now().strftime("%Y-%m-%d")
        with open(self.expenses_file, 'a', encoding='utf-8') as f:
            f.write(f"{exp_id}|{user_id}|{amount}|{category}|{description}|{date}\n")
        return exp_id
    
    def add_loan(self, user_id, amount, monthly, remaining, name="", rate=0):
        """Add a loan record for a user."""
        loan_id = self.get_next_id(self.loans_file)
        start_date = datetime.now().strftime("%Y-%m-%d")
        end_date = (datetime.now() + timedelta(days=remaining*30)).strftime("%Y-%m-%d")
        with open(self.loans_file, 'a', encoding='utf-8') as f:
            f.write(f"{loan_id}|{user_id}|{name}|{amount}|{monthly}|{remaining}|{rate}|{start_date}|{end_date}|active\n")
        return loan_id
    
    def get_user_financial_data(self, user_id, month=None, year=None):
        """
        Get aggregated financial data for a user.
        
        Args:
            user_id: User identifier
            month: Optional month filter (1-12)
            year: Optional year filter
        
        Returns:
            Dictionary with totals, balance, and expense breakdown
        """
        total_income = 0
        # Calculate total income
        try:
            with open(self.incomes_file, 'r', encoding='utf-8') as f:
                lines = f.readlines()
                for line in lines[1:]:
                    parts = line.strip().split('|')
                    if len(parts) >= 5 and int(parts[1]) == user_id:
                        date = parts[4]
                        if month and year:
                            if date.startswith(f"{year}-{month:02d}"):
                                total_income += float(parts[2])
                        else:
                            total_income += float(parts[2])
        except:
            pass
        
        total_expense = 0
        expenses_by_category = {}
        # Calculate total expenses and group by category
        try:
            with open(self.expenses_file, 'r', encoding='utf-8') as f:
                lines = f.readlines()
                for line in lines[1:]:
                    parts = line.strip().split('|')
                    if len(parts) >= 6 and int(parts[1]) == user_id:
                        date = parts[5]
                        add = False
                        if month and year:
                            if date.startswith(f"{year}-{month:02d}"):
                                add = True
                        else:
                            add = True
                        if add:
                            amount = float(parts[2])
                            category = parts[3]
                            total_expense += amount
                            expenses_by_category[category] = expenses_by_category.get(category, 0) + amount
        except:
            pass
        
        total_monthly = 0
        # Calculate total monthly loan payments
        try:
            with open(self.loans_file, 'r', encoding='utf-8') as f:
                lines = f.readlines()
                for line in lines[1:]:
                    parts = line.strip().split('|')
                    if len(parts) >= 10 and int(parts[1]) == user_id and parts[9] == 'active' and int(parts[5]) > 0:
                        total_monthly += float(parts[4])
        except:
            pass
        
        balance = total_income - total_expense - total_monthly
        
        return {
            'total_income': total_income,
            'total_expense': total_expense,
            'total_monthly_payment': total_monthly,
            'balance': balance,
            'expenses_by_category': expenses_by_category
        }
    
    def get_user_goal(self, user_id):
        """Get the most recent financial goal for a user."""
        try:
            with open(self.goals_file, 'r', encoding='utf-8') as f:
                lines = f.readlines()
                for line in reversed(lines[1:]):  # Get most recent
                    parts = line.strip().split('|')
                    if len(parts) >= 6 and int(parts[1]) == user_id:
                        return {
                            'subject': parts[2],
                            'target_amount': float(parts[3]),
                            'achieved': parts[4] == '1'
                        }
        except:
            pass
        return None
    
    def set_goal(self, user_id, subject, target_amount):
        """Set a new financial goal for a user."""
        goal_id = self.get_next_id(self.goals_file)
        created_at = datetime.now().strftime("%Y-%m-%d %H:%M:%S")
        with open(self.goals_file, 'a', encoding='utf-8') as f:
            f.write(f"{goal_id}|{user_id}|{subject}|{target_amount}|0|{created_at}\n")
        return goal_id
    
    def mark_goal_achieved(self, user_id):
        """Mark a user's goal as achieved."""
        goals = []
        with open(self.goals_file, 'r', encoding='utf-8') as f:
            lines = f.readlines()
            header = lines[0]
            goals.append(header)
            for line in lines[1:]:
                parts = line.strip().split('|')
                if len(parts) >= 6 and int(parts[1]) == user_id and parts[4] == '0':
                    parts[4] = '1'  # Set achieved flag
                goals.append('|'.join(parts) + '\n')
        with open(self.goals_file, 'w', encoding='utf-8') as f:
            f.writelines(goals)
    
    def get_all_incomes(self, user_id):
        """Get all income records for a user."""
        incomes = []
        try:
            with open(self.incomes_file, 'r', encoding='utf-8') as f:
                lines = f.readlines()
                for line in lines[1:]:
                    parts = line.strip().split('|')
                    if len(parts) >= 5 and int(parts[1]) == user_id:
                        incomes.append({
                            'id': int(parts[0]),
                            'amount': float(parts[2]),
                            'description': parts[3],
                            'date': parts[4]
                        })
        except:
            pass
        return incomes
    
    def get_all_expenses(self, user_id):
        """Get all expense records for a user."""
        expenses = []
        try:
            with open(self.expenses_file, 'r', encoding='utf-8') as f:
                lines = f.readlines()
                for line in lines[1:]:
                    parts = line.strip().split('|')
                    if len(parts) >= 6 and int(parts[1]) == user_id:
                        expenses.append({
                            'id': int(parts[0]),
                            'amount': float(parts[2]),
                            'category': parts[3],
                            'description': parts[4],
                            'date': parts[5]
                        })
        except:
            pass
        return expenses
    
    def get_all_loans(self, user_id):
        """Get all loan records for a user."""
        loans = []
        try:
            with open(self.loans_file, 'r', encoding='utf-8') as f:
                lines = f.readlines()
                for line in lines[1:]:
                    parts = line.strip().split('|')
                    if len(parts) >= 10 and int(parts[1]) == user_id:
                        loans.append({
                            'id': int(parts[0]),
                            'name': parts[2],
                            'amount': float(parts[3]),
                            'monthly_payment': float(parts[4]),
                            'remaining_months': int(parts[5]),
                            'start_date': parts[7],
                            'status': parts[9]
                        })
        except:
            pass
        return loans
    
    def delete_income(self, income_id, user_id):
        """Delete a specific income record."""
        try:
            with open(self.incomes_file, 'r', encoding='utf-8') as f:
                lines = f.readlines()
            header = lines[0]
            new_lines = [header]
            for line in lines[1:]:
                parts = line.strip().split('|')
                if len(parts) >= 2 and int(parts[0]) == income_id and int(parts[1]) == user_id:
                    continue  # Skip this record
                new_lines.append(line)
            with open(self.incomes_file, 'w', encoding='utf-8') as f:
                f.writelines(new_lines)
            return True
        except:
            return False
    
    def delete_expense(self, expense_id, user_id):
        """Delete a specific expense record."""
        try:
            with open(self.expenses_file, 'r', encoding='utf-8') as f:
                lines = f.readlines()
            header = lines[0]
            new_lines = [header]
            for line in lines[1:]:
                parts = line.strip().split('|')
                if len(parts) >= 2 and int(parts[0]) == expense_id and int(parts[1]) == user_id:
                    continue
                new_lines.append(line)
            with open(self.expenses_file, 'w', encoding='utf-8') as f:
                f.writelines(new_lines)
            return True
        except:
            return False
    
    def delete_loan(self, loan_id, user_id):
        """Delete a specific loan record."""
        try:
            with open(self.loans_file, 'r', encoding='utf-8') as f:
                lines = f.readlines()
            header = lines[0]
            new_lines = [header]
            for line in lines[1:]:
                parts = line.strip().split('|')
                if len(parts) >= 2 and int(parts[0]) == loan_id and int(parts[1]) == user_id:
                    continue
                new_lines.append(line)
            with open(self.loans_file, 'w', encoding='utf-8') as f:
                f.writelines(new_lines)
            return True
        except:
            return False
    
    def get_all_transactions(self, user_id, limit=100):
        """Get combined list of all transactions (incomes, expenses, loans) sorted by date."""
        transactions = []
        
        # Add incomes
        incomes = self.get_all_incomes(user_id)
        for inc in incomes:
            transactions.append({
                'type': 'income',
                'id': inc['id'],
                'amount': inc['amount'],
                'description': inc['description'],
                'date': inc['date']
            })
        
        # Add expenses
        expenses = self.get_all_expenses(user_id)
        for exp in expenses:
            transactions.append({
                'type': 'expense',
                'id': exp['id'],
                'amount': exp['amount'],
                'description': exp['description'],
                'date': exp['date'],
                'category': exp['category']
            })
        
        # Add loans
        loans = self.get_all_loans(user_id)
        for loan in loans:
            transactions.append({
                'type': 'loan',
                'id': loan['id'],
                'amount': loan['amount'],
                'description': loan['name'],
                'date': loan['start_date']
            })
        
        # Sort by date (newest first) and limit
        transactions.sort(key=lambda x: x['date'], reverse=True)
        return transactions[:limit]
    
    def clear_last_month_data(self, user_id):
        """Delete all incomes and expenses from the previous month."""
        last_month = (datetime.now() - timedelta(days=30)).strftime("%Y-%m")
        deleted = False
        
        # Clear incomes from last month
        try:
            with open(self.incomes_file, 'r', encoding='utf-8') as f:
                lines = f.readlines()
            header = lines[0]
            new_lines = [header]
            for line in lines[1:]:
                parts = line.strip().split('|')
                if len(parts) >= 5:
                    if int(parts[1]) == user_id and parts[4].startswith(last_month):
                        deleted = True
                        continue
                new_lines.append(line)
            with open(self.incomes_file, 'w', encoding='utf-8') as f:
                f.writelines(new_lines)
        except:
            pass
        
        # Clear expenses from last month
        try:
            with open(self.expenses_file, 'r', encoding='utf-8') as f:
                lines = f.readlines()
            header = lines[0]
            new_lines = [header]
            for line in lines[1:]:
                parts = line.strip().split('|')
                if len(parts) >= 6:
                    if int(parts[1]) == user_id and parts[5].startswith(last_month):
                        deleted = True
                        continue
                new_lines.append(line)
            with open(self.expenses_file, 'w', encoding='utf-8') as f:
                f.writelines(new_lines)
        except:
            pass
        
        return deleted
    
    def delete_completed_loans(self, user_id):
        """Delete all loans that have been fully paid (remaining_months <= 0)."""
        deleted = False
        try:
            with open(self.loans_file, 'r', encoding='utf-8') as f:
                lines = f.readlines()
            header = lines[0]
            new_lines = [header]
            for line in lines[1:]:
                parts = line.strip().split('|')
                if len(parts) >= 6:
                    if int(parts[1]) == user_id and int(parts[5]) <= 0:
                        deleted = True
                        continue
                new_lines.append(line)
            with open(self.loans_file, 'w', encoding='utf-8') as f:
                f.writelines(new_lines)
        except:
            pass
        return deleted
    
    def export_user_data(self, user_id):
        """Export all user data as a JSON-serializable dictionary."""
        data = {
            "user": None,
            "incomes": [],
            "expenses": [],
            "loans": [],
            "goal": None,
            "export_date": datetime.now().strftime("%Y-%m-%d %H:%M:%S")
        }
        
        # Get user info
        try:
            with open(self.users_file, 'r', encoding='utf-8') as f:
                lines = f.readlines()
                for line in lines[1:]:
                    parts = line.strip().split('|')
                    if len(parts) >= 3 and int(parts[0]) == user_id:
                        data["user"] = {
                            "id": parts[0],
                            "username": parts[1],
                            "created_at": parts[3]
                        }
                        break
        except:
            pass
        
        data["incomes"] = self.get_all_incomes(user_id)
        data["expenses"] = self.get_all_expenses(user_id)
        data["loans"] = self.get_all_loans(user_id)
        data["goal"] = self.get_user_goal(user_id)
        
        return data

# ---------------------------- CURRENCY MANAGER ----------------------------
class CurrencyManager:
    """
    Manages fetching and storing real-time currency exchange rates from TGJU (tgju.org).
    Rates are stored in Toman (Iranian currency unit, 1 Toman = 10 Rials).
    """
    
    def __init__(self):
        self.toman_rates = {}  # Dictionary: code -> (name_fa, name_en, name_zh, price_toman)
        self.last_update = None
        self.last_error = None
        self.update_rates()  # Initial fetch

    @staticmethod
    def _normalize_persian_digits(value: str) -> str:
        """Convert Persian/Arabic digits to Latin digits."""
        if not value:
            return ""
        trans = str.maketrans("۰۱۲۳۴۵۶۷۸۹٬،", "0123456789,,")
        return value.translate(trans)

    def _parse_price(self, text: str):
        """Extract numeric value from price string (handles Persian digits)."""
        if not text:
            return None
        clean = self._normalize_persian_digits(text)
        clean = re.sub(r"[^\d]", "", clean)
        if not clean:
            return None
        try:
            return int(clean)
        except Exception:
            return None

    def _set_fallback(self):
        """Set fallback rates if live fetch fails."""
        self.toman_rates = {
            'USD': ('دلار آمریکا', 'US Dollar', '美元', 174.990),
            'EUR': ('یورو', 'Euro', '欧元', 201.710),
            'GBP': ('پوند انگلیس', 'British Pound', '英镑', 233.410),
            'TRY': ('لیر ترکیه', 'Turkish Lira', '土耳其里拉', 3.805),
            'CNY': ('یوان چین', 'Chinese Yuan', '人民币', 25.860),
            'AED': ('درهم امارات', 'UAE Dirham', '阿联酋迪拉姆', 47.642),
            'CAD': ('دلار کانادا', 'Canadian Dollar', '加拿大元', 125.580),
            'AUD': ('دلار استرالیا', 'Australian Dollar', '澳大利亚元', 123.220),
            'JPY': ('ین ژاپن', 'Japanese Yen', '日元', 109.156),
            'CHF': ('فرانک سوئیس', 'Swiss Franc', '瑞士法郎', 219.690),
            'RUB': ('روبل روسیه', 'Russian Ruble', '俄罗斯卢布', 2.392),
            'INR': ('روپیه هند', 'Indian Rupee', '印度卢比', 1.839),
            'BRL': ('رئال برزیل', 'Brazilian Real', '巴西雷亚尔', 33.880),
            'KRW': ('وون کره', 'South Korean Won', '韩元', 119),
        }
        self.last_update = datetime.now()

    def update_rates(self):
        """Fetch latest currency rates from TGJU website in a background thread."""
        def fetch_rates():
            try:
                headers = {
                    'User-Agent': 'Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36',
                    'Accept': 'text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8',
                    'Accept-Language': 'fa,en;q=0.9',
                    'Cache-Control': 'no-cache',
                    'Pragma': 'no-cache',
                }
                resp = requests.get('https://www.tgju.org/currency', headers=headers, timeout=20)
                resp.raise_for_status()
                html = resp.text

                # Map TGJU symbol IDs to currency codes and names
                symbol_map = {
                    'price_dollar_rl': ('USD', 'دلار آمریکا', 'US Dollar', '美元'),
                    'price_eur': ('EUR', 'یورو', 'Euro', '欧元'),
                    'price_gbp': ('GBP', 'پوند انگلیس', 'British Pound', '英镑'),
                    'price_try': ('TRY', 'لیر ترکیه', 'Turkish Lira', '土耳其里拉'),
                    'price_cny': ('CNY', 'یوان چین', 'Chinese Yuan', '人民币'),
                    'price_aed': ('AED', 'درهم امارات', 'UAE Dirham', '阿联酋迪拉姆'),
                    'price_cad': ('CAD', 'دلار کانادا', 'Canadian Dollar', '加拿大元'),
                    'price_aud': ('AUD', 'دلار استرالیا', 'Australian Dollar', '澳大利亚元'),
                    'price_jpy': ('JPY', 'ین ژاپن', 'Japanese Yen', '日元'),
                    'price_chf': ('CHF', 'فرانک سوئیس', 'Swiss Franc', '瑞士法郎'),
                    'price_rub': ('RUB', 'روبل روسیه', 'Russian Ruble', '俄罗斯卢布'),
                    'price_inr': ('INR', 'روپیه هند', 'Indian Rupee', '印度卢比'),
                    'price_brl': ('BRL', 'رئال برزیل', 'Brazilian Real', '巴西雷亚尔'),
                    'price_krw': ('KRW', 'وون کره', 'South Korean Won', '韩元'),
                }

                # Multiple regex patterns to extract price data
                patterns = [
                    re.compile(r'data-market-row="([^"]+)".*?price(?:__value)?[^>]*>([^<]+)<', re.DOTALL),
                    re.compile(r'data-market-row="([^"]+)".*?class="[^"]*price[^"]*"[^>]*>([^<]+)<', re.DOTALL),
                    re.compile(r'(price_[a-z_]+)[\s\S]{0,300}?(?:data-col="last"[^>]*>|class="[^"]*price[^"]*"[^>]*>)([^<]+)<', re.DOTALL),
                ]

                raw_matches = []
                for pat in patterns:
                    raw_matches.extend(pat.findall(html))

                new_rates = {}
                for row_sym, price_str in raw_matches:
                    if row_sym in symbol_map:
                        code, name_fa, name_en, name_zh = symbol_map[row_sym]
                        price = self._parse_price(price_str)
                        if price is None:
                            continue
                        # TGJU prices are in Rial, convert to Toman (divide by 10)
                        price_toman = max(1, price // 10)
                        new_rates[code] = (name_fa, name_en, name_zh, price_toman)

                # If parsing failed, try direct ID extraction
                if len(new_rates) < 3:
                    for row_sym, (code, name_fa, name_en, name_zh) in symbol_map.items():
                        if code in new_rates:
                            continue
                        m = re.search(
                            row_sym + r'.{0,600}?(?:>([\d\s,٬۰-۹]+)<)',
                            html,
                            re.DOTALL
                        )
                        if m:
                            price = self._parse_price(m.group(1))
                            if price:
                                new_rates[code] = (name_fa, name_en, name_zh, max(1, price // 10))

                if len(new_rates) >= 3:
                    self.toman_rates = dict(sorted(new_rates.items()))
                    self.last_update = datetime.now()
                    self.last_error = None
                else:
                    self.last_error = 'Could not parse enough currency rows from tgju.'
                    self._set_fallback()

            except Exception as e:
                self.last_error = str(e)
                self._set_fallback()

        # Run fetch in daemon thread to avoid blocking UI
        threading.Thread(target=fetch_rates, daemon=True).start()

# ---------------------------- FINANCIAL ANALYZER ----------------------------
class FinancialAnalyzer:
    """Analyzes user financial data to provide insights, scores, and recommendations."""
    
    def __init__(self, db):
        self.db = db
    
    def analyze_spending(self, user_id):
        """
        Perform comprehensive financial analysis for a user.
        
        Returns:
            Dictionary containing health score, savings rate, trends, and recommendations
        """
        now = datetime.now()
        
        # Get current month data
        curr = self.db.get_user_financial_data(user_id, now.month, now.year)
        
        # Get previous month data
        last_month = now.month - 1 if now.month > 1 else 12
        last_year = now.year if now.month > 1 else now.year - 1
        prev = self.db.get_user_financial_data(user_id, last_month, last_year)
        
        # Calculate growth percentages
        income_growth = 0
        if prev['total_income'] > 0:
            income_growth = (curr['total_income'] - prev['total_income']) / prev['total_income'] * 100
        
        expense_growth = 0
        if prev['total_expense'] > 0:
            expense_growth = (curr['total_expense'] - prev['total_expense']) / prev['total_expense'] * 100
        
        # Calculate savings rate (percentage of income saved)
        savings_rate = 0
        if curr['total_income'] > 0:
            savings_rate = (curr['total_income'] - curr['total_expense']) / curr['total_income'] * 100
        
        # Calculate financial health score (0-100)
        health_score = 50  # Base score
        if savings_rate > 30:
            health_score += 30
        elif savings_rate > 20:
            health_score += 20
        elif savings_rate > 10:
            health_score += 10
        elif savings_rate < 0:
            health_score -= 20
        
        health_score = max(0, min(100, health_score))
        
        # Find top spending category
        top_category = max(curr['expenses_by_category'].items(), key=lambda x: x[1]) if curr['expenses_by_category'] else ("ندارد", 0)
        
        # Generate recommendations based on analysis
        recommendations = []
        if savings_rate < 10:
            recommendations.append(TEXTS[current_language]["rec_low_savings"])
        if health_score < 70:
            recommendations.append(TEXTS[current_language]["rec_improve_spending"])
        if expense_growth > 20:
            recommendations.append(TEXTS[current_language]["rec_spending_increase"])
        
        # Determine status message
        if health_score >= 80:
            status = TEXTS[current_language]["status_excellent"]
        elif health_score >= 60:
            status = TEXTS[current_language]["status_good"]
        else:
            status = TEXTS[current_language]["status_need_improvement"]
        
        return {
            "has_data": curr['total_income'] > 0 or curr['total_expense'] > 0,
            "total_income_this_month": curr['total_income'],
            "total_expense_this_month": curr['total_expense'],
            "total_income_last_month": prev['total_income'],
            "total_expense_last_month": prev['total_expense'],
            "savings_rate": savings_rate,
            "average_monthly_expense": curr['total_expense'],
            "financial_health_score": health_score,
            "status": status,
            "recommendations": recommendations,
            "income_growth": income_growth,
            "expense_growth": expense_growth,
            "top_spending_category": top_category[0],
            "top_spending_amount": top_category[1]
        }
    
    def analyze_personality(self, user_id):
        """
        Analyze financial personality type based on spending and saving patterns.
        
        Returns:
            String indicating personality type: 'saver', 'big_spender', 'risk_taker', 'balanced', or 'investor'
        """
        data = self.db.get_user_financial_data(user_id)
        analysis = self.analyze_spending(user_id)
        savings_rate = analysis["savings_rate"]
        categories = data['expenses_by_category']
        loan_total = data['total_monthly_payment']
        total_income = data['total_income']
        
        if savings_rate > 30:
            return "saver"  # High savings rate
        elif savings_rate < 0:
            return "big_spender"  # Spending more than earning
        elif loan_total > total_income * 0.3 if total_income > 0 else False:
            return "risk_taker"  # High debt relative to income
        elif len(categories) > 5:
            return "balanced"  # Diverse spending categories
        else:
            return "investor"  # Default

# ---------------------------- THEME MANAGER ----------------------------
class ThemeManager:
    """Manages light/dark theme colors for the application."""
    
    current_theme = "dark"  # Default theme
    
    @classmethod
    def get_colors(cls):
        """Return color dictionary for current theme."""
        if cls.current_theme == "dark":
            return {
                "bg": "#1a1a2e",
                "card": "#16213e",
                "sidebar": "#0f0f28",
                "primary": "#0f3460",
                "primary_dark": "#1a5fb4",
                "success": "#26a269",
                "success_dark": "#1e7a4f",
                "danger": "#e74c3c",
                "danger_dark": "#c0392b",
                "warning": "#f39c12",
                "warning_dark": "#d68910",
                "info": "#3498db",
                "info_dark": "#2980b9",
                "purple": "#9b59b6",
                "purple_dark": "#7d3c98",
                "text": "#f1f5f9",
                "text_secondary": "#94a3b8",
                "border": "#2d2d44",
                "border_light": "#3a3a5c",
                "hover_bg": "rgba(38, 162, 105, 0.15)",
                "hover_border": "rgba(38, 162, 105, 0.5)",
                "topbar": "#111128",
                "input_bg": "#1e1e38",
                "shadow": QColor(0, 0, 0, 100),
                "menu_bg": "#16213e",
                "menu_text": "#f1f5f9",
                "accent": "#26a269",
                "accent2": "#3498db",
                "chat_user_bg": "#1a5fb4",
                "chat_ai_bg": "#0f3460",
                "scrollbar": "#2d2d44",
                "scrollbar_handle": "#26a269",
            }
        else:  # Light theme
            return {
                "bg": "#f0f4f8",
                "card": "#ffffff",
                "sidebar": "#ffffff",
                "primary": "#e8f0fe",
                "primary_dark": "#1565c0",
                "success": "#1b8a5a",
                "success_dark": "#136843",
                "danger": "#d32f2f",
                "danger_dark": "#b71c1c",
                "warning": "#e65100",
                "warning_dark": "#bf360c",
                "info": "#1565c0",
                "info_dark": "#0d47a1",
                "purple": "#6a1b9a",
                "purple_dark": "#4a148c",
                "text": "#1a1a2e",
                "text_secondary": "#546e7a",
                "border": "#dee3e8",
                "border_light": "#ccd6dd",
                "hover_bg": "rgba(27, 138, 90, 0.08)",
                "hover_border": "rgba(27, 138, 90, 0.4)",
                "topbar": "#ffffff",
                "input_bg": "#f5f7fa",
                "shadow": QColor(0, 0, 0, 20),
                "menu_bg": "#ffffff",
                "menu_text": "#1a1a2e",
                "accent": "#1b8a5a",
                "accent2": "#1565c0",
                "chat_user_bg": "#1565c0",
                "chat_ai_bg": "#e8f0fe",
                "scrollbar": "#dee3e8",
                "scrollbar_handle": "#1b8a5a",
            }
    
    @classmethod
    def toggle(cls):
        """Switch between light and dark themes."""
        cls.current_theme = "light" if cls.current_theme == "dark" else "dark"
        return cls.get_colors()

# ---------------------------- UI HELPER FUNCTIONS ----------------------------
def add_shadow(widget, color=None, radius=25, offset=6):
    """Add a drop shadow effect to a widget."""
    if color is None:
        color = ThemeManager.get_colors()["shadow"]
    shadow = QGraphicsDropShadowEffect()
    shadow.setBlurRadius(radius)
    shadow.setColor(color)
    shadow.setOffset(0, offset)
    widget.setGraphicsEffect(shadow)

def create_glass_card(radius=20):
    """Create a stylish 'glass' card frame with shadow and hover effects."""
    colors = ThemeManager.get_colors()
    card = QFrame()
    card.setStyleSheet(f"""
        QFrame {{
            background-color: {colors['card']};
            border: 1px solid {colors['border_light']};
            border-radius: {radius}px;
        }}
        QFrame:hover {{
            border-color: {colors['hover_border']};
        }}
    """)
    add_shadow(card)
    return card

def create_gradient_button(text, color, height=46):
    """Create a modern gradient button with shadow effects."""
    btn = QPushButton(text)
    btn.setFixedHeight(height)
    btn.setCursor(Qt.PointingHandCursor)
    c = QColor(color)
    lighter = c.lighter(130).name()
    darker = c.darker(140).name()
    ultra_light = c.lighter(150).name()
    
    btn.setStyleSheet(f"""
        QPushButton {{
            background: qlineargradient(x1:0, y1:0, x2:1, y2:1,
                stop:0 {lighter}, stop:0.4 {color}, stop:1 {darker});
            border: 1px solid {darker};
            border-radius: {height//2}px;
            color: white;
            font-weight: 800;
            font-size: 13px;
            padding: 8px 24px;
            letter-spacing: 0.4px;
        }}
        QPushButton:hover {{
            background: qlineargradient(x1:0, y1:1, x2:1, y2:0,
                stop:0 {darker}, stop:0.4 {ultra_light}, stop:1 {lighter});
            border: 1px solid {ultra_light};
        }}
        QPushButton:pressed {{
            background: qlineargradient(x1:0, y1:0, x2:1, y2:1,
                stop:0 {darker}, stop:1 {color});
            padding-top: 10px;
        }}
        QPushButton:disabled {{
            background: qlineargradient(x1:0, y1:0, x2:1, y2:1,
                stop:0 #555, stop:1 #333);
            color: #888;
            border: 1px solid #444;
        }}
    """)
    
    shadow = QGraphicsDropShadowEffect()
    shadow.setBlurRadius(20)
    sc = QColor(color)
    sc.setAlpha(110)
    shadow.setColor(sc)
    shadow.setOffset(0, 5)
    btn.setGraphicsEffect(shadow)
    return btn

def create_sidebar_button(text, accent_color, colors):
    """Create a styled sidebar navigation button."""
    btn = QPushButton(text)
    btn.setFixedHeight(42)
    btn.setCursor(Qt.PointingHandCursor)
    btn.setStyleSheet(f"""
        QPushButton {{
            background: transparent;
            border: none;
            border-radius: 12px;
            color: {colors['text_secondary']};
            font-size: 13px;
            font-weight: 500;
            text-align: left;
            padding-left: 12px;
        }}
        QPushButton:hover {{
            background: qlineargradient(x1:0, y1:0, x2:1, y2:0,
                stop:0 {accent_color}30, stop:1 transparent);
            color: {accent_color};
            border-left: 3px solid {accent_color};
            padding-left: 9px;
        }}
        QPushButton:pressed {{
            background: qlineargradient(x1:0, y1:0, x2:1, y2:0,
                stop:0 {accent_color}50, stop:1 transparent);
        }}
    """)
    return btn

# ---------------------------- ANIMATED BAR CHART ----------------------------
class AnimatedBarChart(QWidget):
    """Custom animated bar chart widget with smooth transition animation."""
    
    def __init__(self, parent=None):
        super().__init__(parent)
        self._animation_progress = 0  # 0 to 100
        self.labels = []
        self.values = []
        self.colors_list = []
        self.setMinimumHeight(350)
        
        # Setup property animation for smooth bar growth
        self.anim = QPropertyAnimation(self, b"animationProgress")
        self.anim.setDuration(1000)
        self.anim.setEasingCurve(QEasingCurve.OutCubic)
        self.anim.setStartValue(0)
        self.anim.setEndValue(100)
    
    @pyqtProperty(float)
    def animationProgress(self):
        return self._animation_progress
    
    @animationProgress.setter
    def animationProgress(self, value):
        self._animation_progress = value
        self.update()  # Trigger repaint
    
    def set_data(self, labels, values, colors):
        """Set chart data and start animation."""
        self.labels = labels
        self.values = values
        self.colors_list = colors
        self._animation_progress = 0
        self.anim.start()
    
    def paintEvent(self, event):
        """Draw the bar chart with current animation progress."""
        if not self.values or len(self.values) == 0:
            return
            
        p = QPainter(self)
        p.setRenderHint(QPainter.Antialiasing)
        
        w = self.width()
        h = self.height()
        margin_left = 50
        margin_right = 30
        margin_top = 40
        margin_bottom = 50
        
        chart_w = w - margin_left - margin_right
        chart_h = h - margin_top - margin_bottom
        
        if chart_w <= 0 or chart_h <= 0:
            p.end()
            return
        
        max_val = max(self.values) if max(self.values) > 0 else 1
        bar_count = len(self.values)
        bar_spacing = chart_w / bar_count
        bar_width = bar_spacing * 0.55
        
        colors = ThemeManager.get_colors()
        text_color = QColor(colors['text'])
        text_secondary_color = QColor(colors['text_secondary'])
        
        # Draw horizontal grid lines
        p.setPen(QPen(QColor(255, 255, 255, 20), 1))
        for i in range(5):
            y = margin_top + chart_h * i / 4
            p.drawLine(margin_left, int(y), w - margin_right, int(y))
        
        # Draw baseline
        p.setPen(QPen(QColor(255, 255, 255, 60), 2))
        p.drawLine(margin_left, h - margin_bottom, w - margin_right, h - margin_bottom)
        
        progress_factor = self._animation_progress / 100.0
        
        # Draw each bar
        for i, (label, val, col) in enumerate(zip(self.labels, self.values, self.colors_list)):
            x = margin_left + i * bar_spacing + (bar_spacing - bar_width) / 2
            full_height = (val / max_val * chart_h) if max_val > 0 else 0
            bar_h = full_height * progress_factor
            y = h - margin_bottom - bar_h
            
            # Gradient fill for bars
            gradient = QLinearGradient(x, y, x, h - margin_bottom)
            gradient.setColorAt(0, QColor(col))
            gradient.setColorAt(1, QColor(col).darker(160))
            p.setBrush(QBrush(gradient))
            p.setPen(Qt.NoPen)
            p.drawRoundedRect(QRect(int(x), int(y), int(bar_width), int(bar_h)), 10, 10)
            
            # Draw value label above bar
            p.setPen(QPen(text_color))
            p.setFont(QFont("Segoe UI", 10))
            p.drawText(QRect(int(x) - 5, int(y) - 25, int(bar_width) + 10, 20), Qt.AlignCenter, f"{val:,.0f}")
            
            # Draw category label below bar
            p.setPen(QPen(text_secondary_color))
            p.setFont(QFont("Segoe UI", 10))
            p.drawText(QRect(int(x) - 5, h - margin_bottom + 8, int(bar_width) + 10, 30), Qt.AlignCenter, label)
        
        p.end()

# ---------------------------- ANIMATED PIE CHART ----------------------------
class AnimatedPieChart(QWidget):
    """Custom animated pie chart widget with smooth spin-up animation."""
    
    def __init__(self, parent=None):
        super().__init__(parent)
        self._animation_angle = 0  # Total angle drawn so far
        self.labels = []
        self.values = []
        self.colors_list = []
        self.setMinimumHeight(350)
        
        # Animation that builds up to 360 * 16 (full circle in 1/16 degree units)
        self.anim = QPropertyAnimation(self, b"animationAngle")
        self.anim.setDuration(1200)
        self.anim.setEasingCurve(QEasingCurve.OutCubic)
        self.anim.setStartValue(0)
        self.anim.setEndValue(360 * 16)
    
    @pyqtProperty(float)
    def animationAngle(self):
        return self._animation_angle
    
    @animationAngle.setter
    def animationAngle(self, value):
        self._animation_angle = value
        self.update()
    
    def set_data(self, labels, values, colors):
        """Set pie chart data and start animation."""
        self.labels = labels
        self.values = values
        self.colors_list = colors
        self._animation_angle = 0
        self.anim.start()
    
    def paintEvent(self, event):
        """Draw the pie chart with current animation progress."""
        if not self.values or len(self.values) == 0:
            return
            
        p = QPainter(self)
        p.setRenderHint(QPainter.Antialiasing)
        
        w = self.width()
        h = self.height()
        cx = w // 2
        cy = h // 2 - 15
        radius = min(w, h) // 2 - 50
        
        if radius <= 0:
            p.end()
            return
        
        total = sum(self.values)
        if total == 0:
            p.end()
            return
        
        colors = ThemeManager.get_colors()
        text_color = QColor(colors['text'])
        card_color = QColor(colors['card'])
        
        # Draw slices based on animation progress
        start_angle = 90 * 16  # Start from top (12 o'clock)
        for i, (val, col) in enumerate(zip(self.values, self.colors_list)):
            span = int(val / total * self._animation_angle)
            if span <= 0:
                continue
            
            gradient = QLinearGradient(cx - radius, cy - radius, cx + radius, cy + radius)
            gradient.setColorAt(0, QColor(col))
            gradient.setColorAt(1, QColor(col).darker(120))
            p.setBrush(QBrush(gradient))
            p.setPen(QPen(card_color, 3))
            p.drawPie(QRect(cx - radius, cy - radius, radius * 2, radius * 2), int(start_angle), int(span))
            start_angle += span
        
        # Draw legend
        p.setFont(QFont("Segoe UI", 10))
        legend_y = cy + radius + 25
        legend_x = 30
        for i, (label, val) in enumerate(zip(self.labels, self.values)):
            pct = val / total * 100
            p.setPen(QPen(QColor(self.colors_list[i % len(self.colors_list)]), 1))
            p.setBrush(QBrush(QColor(self.colors_list[i % len(self.colors_list)])))
            p.drawEllipse(legend_x, legend_y - 8, 12, 12)
            p.setPen(QPen(text_color))
            p.drawText(legend_x + 18, legend_y, f"{label}: {pct:.1f}%")
            legend_y += 22
        
        p.end()

# ---------------------------- MAIN WINDOW ----------------------------
class MainWindow(QMainWindow):
    """Main application window containing all financial management features."""
    
    def __init__(self, user_id, username):
        super().__init__()
        self.user_id = user_id
        self.username = username
        self.db = DatabaseManager()
        self.analyzer = FinancialAnalyzer(self.db)
        self.currency_manager = CurrencyManager()
        self.current_currency_code = "IRR"
        self.current_chart = "comparison"
        self.sidebar_visible = True
        self.sidebar_width = 250
        
        # Setup window properties
        self.setWindowTitle(TEXTS[current_language]["title"])
        self.setMinimumSize(1200, 700)
        self.resize(1300, 800)
        
        if os.path.exists("pycash.png"):
            self.setWindowIcon(QIcon("pycash.png"))
        
        self.apply_stylesheet()
        self.init_ui()
        self.update_all()
        self.update_analysis()
        self.update_currency_table()
        
        # Refresh currency rates after a delay to allow background fetch
        QTimer.singleShot(4000, self.update_currency_table)
        
        # Setup clock timer
        self.timer = QTimer()
        self.timer.timeout.connect(self.update_clock)
        self.timer.start(1000)
        self.update_clock()
    
    def update_clock(self):
        """Update the clock display in the top bar."""
        now = datetime.now()
        self.clock_label.setText(now.strftime(TEXTS[current_language]["clock_format"]))
    
    def apply_stylesheet(self):
        """Apply the current theme's stylesheet to the entire application."""
        colors = ThemeManager.get_colors()
        self.setStyleSheet(f"""
            QMainWindow {{
                background-color: {colors["bg"]};
            }}
            QWidget {{
                font-family: "Segoe UI", "Tahoma", sans-serif;
            }}
            QLabel {{
                color: {colors["text"]};
                background: transparent;
            }}
            QLineEdit {{
                background-color: {colors['input_bg']};
                border: 1.5px solid {colors['border_light']};
                border-radius: 12px;
                padding: 10px 16px;
                color: {colors["text"]};
                font-size: 13px;
                selection-background-color: {colors['accent']};
            }}
            QLineEdit:focus {{
                border: 2px solid {colors["accent"]};
                background-color: {colors['card']};
                color: {colors['text']};
            }}
            QLineEdit:hover {{
                border-color: {colors['border_light']};
                background-color: {colors['card']};
            }}
            QComboBox {{
                background-color: {colors['input_bg']};
                border: 1.5px solid {colors['border_light']};
                border-radius: 10px;
                padding: 7px 12px;
                color: {colors["text"]};
                font-size: 13px;
            }}
            QComboBox:hover {{
                border-color: {colors['accent']};
            }}
            QComboBox::drop-down {{
                border: none;
                width: 20px;
            }}
            QComboBox QAbstractItemView {{
                background-color: {colors['card']};
                color: {colors['text']};
                selection-background-color: {colors['hover_bg']};
                border: 1px solid {colors['border_light']};
                border-radius: 8px;
                padding: 4px;
            }}
            QTableWidget {{
                background-color: {colors['card']};
                border: 1px solid {colors['border_light']};
                border-radius: 14px;
                color: {colors['text']};
                gridline-color: {colors['border']};
                font-size: 13px;
                alternate-background-color: {colors['input_bg']};
            }}
            QTableWidget::item {{
                color: {colors['text']};
                padding: 10px 8px;
            }}
            QTableWidget::item:selected {{
                background-color: {colors['hover_bg']};
                color: {colors['accent']};
            }}
            QTableWidget::item:hover {{
                background-color: {colors['hover_bg']};
            }}
            QHeaderView::section {{
                background: qlineargradient(x1:0, y1:0, x2:0, y2:1,
                    stop:0 {colors['primary']}, stop:1 {colors['input_bg']});
                color: {colors['text_secondary']};
                padding: 10px 8px;
                border: none;
                border-bottom: 2px solid {colors['accent']};
                font-weight: 600;
                font-size: 12px;
                text-transform: uppercase;
                letter-spacing: 0.5px;
            }}
            QScrollArea {{
                background: transparent;
                border: none;
            }}
            QScrollArea QWidget {{
                color: {colors['text']};
            }}
            QScrollBar:vertical {{
                background: {colors['scrollbar']};
                width: 6px;
                border-radius: 3px;
                margin: 0;
            }}
            QScrollBar::handle:vertical {{
                background: {colors['scrollbar_handle']};
                border-radius: 3px;
                min-height: 30px;
            }}
            QScrollBar::handle:vertical:hover {{
                background: {colors['accent']};
            }}
            QScrollBar::add-line:vertical, QScrollBar::sub-line:vertical {{
                height: 0;
            }}
            QScrollBar:horizontal {{
                background: {colors['scrollbar']};
                height: 6px;
                border-radius: 3px;
            }}
            QScrollBar::handle:horizontal {{
                background: {colors['scrollbar_handle']};
                border-radius: 3px;
                min-width: 30px;
            }}
            QProgressBar {{
                border: none;
                border-radius: 8px;
                text-align: center;
                color: white;
                background-color: {colors['input_bg']};
                font-weight: 700;
                font-size: 12px;
            }}
            QProgressBar::chunk {{
                background: qlineargradient(x1:0, y1:0, x2:1, y2:0,
                    stop:0 {colors['success']}, stop:1 {colors['info']});
                border-radius: 8px;
            }}
            QPushButton {{
                font-family: inherit;
            }}
            QMenu {{
                background-color: {colors['menu_bg']};
                color: {colors['menu_text']};
                border: 1px solid {colors['border_light']};
                border-radius: 12px;
                padding: 6px;
            }}
            QMenu::item {{
                padding: 10px 20px;
                border-radius: 8px;
                font-size: 13px;
            }}
            QMenu::item:selected {{
                background-color: {colors['hover_bg']};
                color: {colors['accent']};
            }}
            QMenu::separator {{
                height: 1px;
                background: {colors['border']};
                margin: 4px 8px;
            }}
            QDialog {{
                background-color: {colors['bg']};
            }}
            QMessageBox {{
                background-color: {colors['bg']};
            }}
            QMessageBox QLabel {{
                color: {colors['text']};
                font-size: 14px;
            }}
            QMessageBox QPushButton {{
                background: qlineargradient(x1:0, y1:0, x2:1, y2:0,
                    stop:0 {colors['accent']}, stop:1 {colors['info']});
                color: white;
                border: none;
                border-radius: 10px;
                padding: 8px 24px;
                font-weight: 700;
                min-width: 80px;
            }}
            QToolTip {{
                background-color: {colors['card']};
                color: {colors['text']};
                border: 1px solid {colors['accent']};
                border-radius: 8px;
                padding: 6px 12px;
                font-size: 12px;
            }}
            QGroupBox {{
                color: {colors['text']};
                border: 1px solid {colors['border_light']};
                border-radius: 12px;
                margin-top: 12px;
                padding-top: 8px;
                font-weight: 600;
            }}
            QGroupBox::title {{
                color: {colors['accent']};
                subcontrol-origin: margin;
                left: 12px;
                padding: 0 6px;
            }}
        """)
    
    def init_ui(self):
        """Initialize the main user interface layout."""
        central = QWidget()
        self.setCentralWidget(central)
        main_layout = QHBoxLayout(central)
        main_layout.setContentsMargins(12, 12, 12, 12)
        main_layout.setSpacing(12)
        
        # ---------------------------- SIDEBAR ----------------------------
        self.sidebar = QFrame()
        self.sidebar.setObjectName("sidebar")
        self.sidebar.setFixedWidth(self.sidebar_width)
        colors = ThemeManager.get_colors()
        self.sidebar.setStyleSheet(f"""
            QFrame#sidebar {{
                background: qlineargradient(x1:0, y1:0, x2:0, y2:1,
                    stop:0 {colors['card']}, stop:1 {colors['sidebar']});
                border: 1px solid {colors['border_light']};
                border-radius: 20px;
            }}
        """)
        add_shadow(self.sidebar, radius=30, offset=8)
        
        sidebar_layout = QVBoxLayout(self.sidebar)
        sidebar_layout.setContentsMargins(12, 22, 12, 22)
        sidebar_layout.setSpacing(4)
        
        # Logo
        if os.path.exists("pycash.png"):
            logo_label = QLabel()
            pixmap = QPixmap("pycash.png")
            scaled_pixmap = pixmap.scaled(60, 60, Qt.KeepAspectRatio, Qt.SmoothTransformation)
            logo_label.setPixmap(scaled_pixmap)
            logo_label.setAlignment(Qt.AlignCenter)
            sidebar_layout.addWidget(logo_label)
        
        # App title
        app_name = QLabel("PyCash")
        app_name.setAlignment(Qt.AlignCenter)
        app_name.setStyleSheet(f"""
            font-size: 26px;
            font-weight: 900;
            color: {colors['accent']};
            padding: 6px 0px 2px 0px;
            letter-spacing: 2px;
        """)
        sidebar_layout.addWidget(app_name)
        
        # Version label
        version_lbl = QLabel("v3.0")
        version_lbl.setAlignment(Qt.AlignCenter)
        version_lbl.setStyleSheet(f"font-size: 11px; color: {colors['text_secondary']}; margin-bottom: 12px;")
        sidebar_layout.addWidget(version_lbl)
        
        # Separator
        sep = QFrame()
        sep.setFixedHeight(1)
        sep.setStyleSheet(f"background: qlineargradient(x1:0,y1:0,x2:1,y2:0, stop:0 transparent, stop:0.5 {colors['border_light']}, stop:1 transparent); border: none;")
        sidebar_layout.addWidget(sep)
        sidebar_layout.addSpacing(8)
        
        # Navigation section header
        nav_lbl = QLabel("NAVIGATION")
        nav_lbl.setStyleSheet(f"font-size: 10px; font-weight: 700; color: {colors['text_secondary']}; padding-left: 14px; letter-spacing: 1.5px;")
        sidebar_layout.addWidget(nav_lbl)
        sidebar_layout.addSpacing(4)
        
        # Create sidebar navigation buttons
        self.sidebar_btns = []
        sidebar_items = [
            ("💰", TEXTS[current_language]["transactions"], self.show_transactions, colors['success']),
            ("📊", TEXTS[current_language]["charts"], self.show_charts, colors['info']),
            ("📈", TEXTS[current_language]["report"], self.show_report, colors['warning']),
            ("💱", TEXTS[current_language]["currency_rates"], self.show_currency, colors['purple']),
            ("📉", TEXTS[current_language]["analysis"], self.show_analysis, colors['danger']),
            ("🎯", TEXTS[current_language]["goal"], self.show_goal, colors['success']),
            ("🧠", TEXTS[current_language]["personality"], self.show_personality, colors['info']),
        ]
        
        for icon, text, slot, accent_color in sidebar_items:
            btn = create_sidebar_button(f"  {icon}  {text}", accent_color, colors)
            btn.clicked.connect(slot)
            sidebar_layout.addWidget(btn)
            self.sidebar_btns.append(btn)
        
        sidebar_layout.addSpacing(12)
        
        # AI Assistant section
        sep2 = QFrame()
        sep2.setFixedHeight(1)
        sep2.setStyleSheet(f"background: qlineargradient(x1:0,y1:0,x2:1,y2:0, stop:0 transparent, stop:0.5 {colors['border_light']}, stop:1 transparent); border: none;")
        sidebar_layout.addWidget(sep2)
        sidebar_layout.addSpacing(8)
        
        ai_lbl = QLabel("AI ASSISTANT")
        ai_lbl.setStyleSheet(f"font-size: 10px; font-weight: 700; color: {colors['purple']}; padding-left: 14px; letter-spacing: 1.5px;")
        sidebar_layout.addWidget(ai_lbl)
        sidebar_layout.addSpacing(4)
        
        ai_nav_btn = create_sidebar_button(f"  🤖  {TEXTS[current_language]['ai_assistant']}", colors['purple'], colors)
        ai_nav_btn.clicked.connect(self.show_ai_assistant)
        sidebar_layout.addWidget(ai_nav_btn)
        self.sidebar_btns.append(ai_nav_btn)
        
        sidebar_layout.addStretch()
        
        # Logout button
        sep3 = QFrame()
        sep3.setFixedHeight(1)
        sep3.setStyleSheet(f"background: qlineargradient(x1:0,y1:0,x2:1,y2:0, stop:0 transparent, stop:0.5 {colors['border_light']}, stop:1 transparent); border: none;")
        sidebar_layout.addWidget(sep3)
        sidebar_layout.addSpacing(8)
        
        logout_btn = QPushButton(f"  🚪  {TEXTS[current_language]['logout_btn']}")
        logout_btn.setFixedHeight(42)
        logout_btn.setCursor(Qt.PointingHandCursor)
        logout_btn.setStyleSheet(f"""
            QPushButton {{
                background: transparent;
                border: 1px solid {colors['border_light']};
                border-radius: 12px;
                color: {colors['danger']};
                font-size: 13px;
                font-weight: 500;
                text-align: left;
                padding-left: 10px;
            }}
            QPushButton:hover {{
                background-color: {colors['danger']}18;
                border-color: {colors['danger']};
                color: {colors['danger']};
            }}
        """)
        logout_btn.clicked.connect(self.logout)
        sidebar_layout.addWidget(logout_btn)
        
        # ---------------------------- CONTENT AREA ----------------------------
        self.content_wrapper = QWidget()
        content_layout = QVBoxLayout(self.content_wrapper)
        content_layout.setContentsMargins(0, 0, 0, 0)
        content_layout.setSpacing(10)
        
        # Top bar
        top_bar = QFrame()
        top_bar.setObjectName("topbar")
        top_bar.setFixedHeight(70)
        top_bar.setStyleSheet(f"""
            QFrame#topbar {{
                background: qlineargradient(x1:0, y1:0, x2:1, y2:0,
                    stop:0 {colors['card']}, stop:1 {colors['topbar']});
                border: 1px solid {colors['border_light']};
                border-radius: 20px;
            }}
        """)
        add_shadow(top_bar, radius=18, offset=4)
        
        top_layout = QHBoxLayout(top_bar)
        top_layout.setContentsMargins(16, 8, 16, 8)
        
        # Sidebar toggle button
        self.toggle_btn = QPushButton("☰")
        self.toggle_btn.setFixedSize(45, 45)
        self.toggle_btn.setCursor(Qt.PointingHandCursor)
        self.toggle_btn.setToolTip(TEXTS[current_language]["sidebar_toggle"])
        self.toggle_btn.setStyleSheet(f"""
            QPushButton {{
                background: {colors['input_bg']};
                border: 1.5px solid {colors['border_light']};
                border-radius: 22px;
                font-size: 18px;
                color: {colors['text']};
                font-weight: bold;
            }}
            QPushButton:hover {{
                background: {colors['hover_bg']};
                border-color: {colors['accent']};
                color: {colors['accent']};
            }}
        """)
        self.toggle_btn.clicked.connect(self.toggle_sidebar)
        top_layout.addWidget(self.toggle_btn)
        
        # Logo in top bar
        if os.path.exists("pycash.png"):
            top_logo = QLabel()
            pixmap = QPixmap("pycash.png")
            scaled_pixmap = pixmap.scaled(35, 35, Qt.KeepAspectRatio, Qt.SmoothTransformation)
            top_logo.setPixmap(scaled_pixmap)
            top_layout.addWidget(top_logo)
        
        # Page title
        self.title_label = QLabel(TEXTS[current_language]["transactions"])
        self.title_label.setStyleSheet("font-size: 20px; font-weight: bold;")
        top_layout.addWidget(self.title_label)
        
        top_layout.addStretch()
        
        # User display
        self.user_label = QLabel(f"👤 {self.username}")
        self.user_label.setStyleSheet(f"""
            background: qlineargradient(x1:0, y1:0, x2:1, y2:0,
                stop:0 {colors['success']}22, stop:1 {colors['info']}22);
            border: 1px solid {colors['success']}44;
            padding: 8px 18px;
            border-radius: 25px;
            font-weight: 700;
            font-size: 13px;
            color: {colors['success']};
        """)
        top_layout.addWidget(self.user_label)
        
        # Clock
        self.clock_label = QLabel()
        self.clock_label.setStyleSheet("font-family: monospace; font-size: 12px;")
        top_layout.addWidget(self.clock_label)
        
        # Currency selector
        currency_label = QLabel("💰")
        currency_label.setStyleSheet("font-size: 16px;")
        top_layout.addWidget(currency_label)
        
        self.currency_combo = QComboBox()
        for code in currency_info.keys():
            self.currency_combo.addItem(f"{code}")
        self.currency_combo.setFixedWidth(80)
        self.currency_combo.currentIndexChanged.connect(self.change_currency)
        top_layout.addWidget(self.currency_combo)
        
        # Theme toggle button
        self.theme_btn = QPushButton("🌙")
        self.theme_btn.setFixedSize(45, 45)
        self.theme_btn.setCursor(Qt.PointingHandCursor)
        self.theme_btn.setStyleSheet(f"""
            QPushButton {{
                background: {colors['input_bg']};
                border: 1px solid {colors['border']};
                border-radius: 22px;
                font-size: 20px;
            }}
            QPushButton:hover {{
                background: {colors['hover_bg']};
            }}
        """)
        self.theme_btn.clicked.connect(self.toggle_theme)
        top_layout.addWidget(self.theme_btn)
        
        # Language toggle button
        self.lang_btn = QPushButton(LANGUAGE_FLAGS[current_language])
        self.lang_btn.setFixedSize(45, 45)
        self.lang_btn.setCursor(Qt.PointingHandCursor)
        self.lang_btn.setToolTip(TEXTS[current_language]["language"])
        self.lang_btn.setStyleSheet(f"""
            QPushButton {{
                background: {colors['input_bg']};
                border: 1px solid {colors['border']};
                border-radius: 22px;
                font-size: 18px;
            }}
            QPushButton:hover {{
                background: {colors['hover_bg']};
            }}
        """)
        self.lang_btn.clicked.connect(self.toggle_language)
        top_layout.addWidget(self.lang_btn)
        
        # Menu button
        menu_btn = QPushButton("⚙️")
        menu_btn.setFixedSize(45, 45)
        menu_btn.setCursor(Qt.PointingHandCursor)
        menu_btn.setStyleSheet(f"""
            QPushButton {{
                background: {colors['input_bg']};
                border: 1px solid {colors['border']};
                border-radius: 22px;
                font-size: 20px;
            }}
            QPushButton:hover {{
                background: {colors['hover_bg']};
            }}
        """)
        menu_btn.clicked.connect(self.show_menu)
        top_layout.addWidget(menu_btn)
        
        content_layout.addWidget(top_bar)
        
        # Stacked widget for different pages
        self.stack = QStackedWidget()
        content_layout.addWidget(self.stack, 1)
        
        # Create all UI pages
        self.transactions_widget = self.create_transactions_ui()
        self.charts_widget = self.create_charts_ui()
        self.report_widget = self.create_report_ui()
        self.currency_widget = self.create_currency_ui()
        self.analysis_widget = self.create_analysis_ui()
        self.goal_widget = self.create_goal_ui()
        self.personality_widget = self.create_personality_ui()
        self.ai_widget = self.create_ai_chat_ui()
        
        # Add pages to stack
        self.stack.addWidget(self.transactions_widget)
        self.stack.addWidget(self.charts_widget)
        self.stack.addWidget(self.report_widget)
        self.stack.addWidget(self.currency_widget)
        self.stack.addWidget(self.analysis_widget)
        self.stack.addWidget(self.goal_widget)
        self.stack.addWidget(self.personality_widget)
        self.stack.addWidget(self.ai_widget)
        
        # Final layout assembly
        main_layout.addWidget(self.sidebar)
        main_layout.addWidget(self.content_wrapper, 1)
        
        # Show initial page
        self.show_transactions()
    
    # ---------------------------- UI PAGE CREATION METHODS ----------------------------
    def create_transactions_ui(self):
        """Create the transactions page with income, expense, and loan input forms."""
        widget = QWidget()
        main_layout = QVBoxLayout(widget)
        main_layout.setContentsMargins(8, 8, 8, 8)
        main_layout.setSpacing(12)
        
        columns_layout = QHBoxLayout()
        columns_layout.setSpacing(14)
        
        # ----- Income Card -----
        inc_card = create_glass_card(22)
        inc_layout = QVBoxLayout(inc_card)
        inc_layout.setSpacing(12)
        inc_layout.setContentsMargins(20, 20, 20, 20)
        
        inc_icon = QLabel("💰")
        inc_icon.setStyleSheet("font-size: 48px;")
        inc_icon.setAlignment(Qt.AlignCenter)
        inc_layout.addWidget(inc_icon)
        
        inc_title = QLabel(TEXTS[current_language]["income_title"])
        inc_title.setStyleSheet("font-size: 20px; font-weight: bold; color: #10b981;")
        inc_title.setAlignment(Qt.AlignCenter)
        inc_layout.addWidget(inc_title)
        
        self.inc_amount = QLineEdit()
        self.inc_amount.setPlaceholderText(TEXTS[current_language]["income_placeholder"])
        format_number_input(self.inc_amount)
        self.inc_desc = QLineEdit()
        self.inc_desc.setPlaceholderText(TEXTS[current_language]["optional_description"])
        
        inc_btn = create_gradient_button(f"✅ {TEXTS[current_language]['add_income']}", "#10b981")
        inc_btn.clicked.connect(self.add_income)
        
        inc_layout.addWidget(self.inc_amount)
        inc_layout.addWidget(self.inc_desc)
        inc_layout.addWidget(inc_btn)
        inc_layout.addStretch()
        
        # ----- Expense Card -----
        exp_card = create_glass_card(22)
        exp_layout = QVBoxLayout(exp_card)
        exp_layout.setSpacing(12)
        exp_layout.setContentsMargins(20, 20, 20, 20)
        
        exp_icon = QLabel("💸")
        exp_icon.setStyleSheet("font-size: 48px;")
        exp_icon.setAlignment(Qt.AlignCenter)
        exp_layout.addWidget(exp_icon)
        
        exp_title = QLabel(TEXTS[current_language]["expense_title"])
        exp_title.setStyleSheet("font-size: 20px; font-weight: bold; color: #e74c3c;")
        exp_title.setAlignment(Qt.AlignCenter)
        exp_layout.addWidget(exp_title)
        
        self.exp_amount = QLineEdit()
        self.exp_amount.setPlaceholderText(TEXTS[current_language]["expense_amount_placeholder"])
        format_number_input(self.exp_amount)
        self.exp_cat = QLineEdit()
        self.exp_cat.setPlaceholderText(TEXTS[current_language]["expense_category_placeholder"])
        self.exp_desc = QLineEdit()
        self.exp_desc.setPlaceholderText(TEXTS[current_language]["optional_description"])
        
        exp_btn = create_gradient_button(f"❌ {TEXTS[current_language]['add_expense']}", "#e74c3c")
        exp_btn.clicked.connect(self.add_expense)
        
        exp_layout.addWidget(self.exp_amount)
        exp_layout.addWidget(self.exp_cat)
        exp_layout.addWidget(self.exp_desc)
        exp_layout.addWidget(exp_btn)
        exp_layout.addStretch()
        
        # ----- Loan Card -----
        loan_card = create_glass_card(22)
        loan_layout = QVBoxLayout(loan_card)
        loan_layout.setSpacing(12)
        loan_layout.setContentsMargins(20, 20, 20, 20)
        
        loan_icon = QLabel("🏦")
        loan_icon.setStyleSheet("font-size: 48px;")
        loan_icon.setAlignment(Qt.AlignCenter)
        loan_layout.addWidget(loan_icon)
        
        loan_title = QLabel(TEXTS[current_language]["loan_title"])
        loan_title.setStyleSheet("font-size: 20px; font-weight: bold; color: #f39c12;")
        loan_title.setAlignment(Qt.AlignCenter)
        loan_layout.addWidget(loan_title)
        
        self.loan_name = QLineEdit()
        self.loan_name.setPlaceholderText(TEXTS[current_language]["loan_name_placeholder"])
        self.loan_amount = QLineEdit()
        self.loan_amount.setPlaceholderText(TEXTS[current_language]["loan_amount_placeholder"])
        format_number_input(self.loan_amount)
        self.loan_monthly = QLineEdit()
        self.loan_monthly.setPlaceholderText(TEXTS[current_language]["monthly_payment_placeholder"])
        format_number_input(self.loan_monthly)
        self.loan_months = QLineEdit()
        self.loan_months.setPlaceholderText(TEXTS[current_language]["remaining_months_placeholder"])
        
        loan_btn = create_gradient_button(f"⚡ {TEXTS[current_language]['add_loan']}", "#f39c12")
        loan_btn.clicked.connect(self.add_loan)
        
        loan_layout.addWidget(self.loan_name)
        loan_layout.addWidget(self.loan_amount)
        loan_layout.addWidget(self.loan_monthly)
        loan_layout.addWidget(self.loan_months)
        loan_layout.addWidget(loan_btn)
        loan_layout.addStretch()
        
        columns_layout.addWidget(inc_card)
        columns_layout.addWidget(exp_card)
        columns_layout.addWidget(loan_card)
        
        main_layout.addLayout(columns_layout)
        return widget
    
    def create_charts_ui(self):
        """Create the charts page with buttons for different chart types."""
        widget = QWidget()
        layout = QVBoxLayout(widget)
        layout.setContentsMargins(8, 8, 8, 8)
        layout.setSpacing(12)
        
        # Chart type buttons
        btn_layout = QHBoxLayout()
        btn_layout.setSpacing(10)
        
        self.btn1 = create_gradient_button(f"📊 {TEXTS[current_language]['chart_comparison']}", "#10b981", 44)
        self.btn2 = create_gradient_button(f"🥧 {TEXTS[current_language]['chart_distribution']}", "#3b82f6", 44)
        self.btn3 = create_gradient_button(f"⚖️ {TEXTS[current_language]['chart_financial']}", "#f59e0b", 44)
        
        self.btn1.clicked.connect(lambda: self.draw_chart("comparison"))
        self.btn2.clicked.connect(lambda: self.draw_chart("pie"))
        self.btn3.clicked.connect(lambda: self.draw_chart("balance"))
        
        btn_layout.addWidget(self.btn1)
        btn_layout.addWidget(self.btn2)
        btn_layout.addWidget(self.btn3)
        layout.addLayout(btn_layout)
        
        # Chart display container
        self.chart_container = create_glass_card(22)
        self.chart_container.setMinimumHeight(480)
        self.chart_container_layout = QVBoxLayout(self.chart_container)
        self.chart_container_layout.setContentsMargins(12, 12, 12, 12)
        layout.addWidget(self.chart_container, 1)
        
        return widget
    
    def create_report_ui(self):
        """Create the financial report page with stats cards, management buttons, and transaction list."""
        widget = QWidget()
        layout = QVBoxLayout(widget)
        layout.setContentsMargins(8, 8, 8, 8)
        layout.setSpacing(12)
        
        # Statistics cards row
        cards_layout = QHBoxLayout()
        cards_layout.setSpacing(10)
        
        self.report_cards = {}
        card_data = [
            ("lbl_income", f"💰 {TEXTS[current_language]['total_income']}", "#10b981"),
            ("lbl_expense", f"💸 {TEXTS[current_language]['total_expense']}", "#ef4444"),
            ("lbl_loan", f"🏦 {TEXTS[current_language]['monthly_payment']}", "#f59e0b"),
            ("lbl_balance", f"⚖️ {TEXTS[current_language]['balance']}", "#3b82f6"),
        ]
        
        for key, title, color in card_data:
            card = QFrame()
            card.setMinimumHeight(110)
            card.setStyleSheet(f"""
                QFrame {{
                    background: qlineargradient(x1:0, y1:0, x2:0, y2:1,
                        stop:0 {color}15, stop:1 transparent);
                    border: 1px solid {color}33;
                    border-top: 3px solid {color};
                    border-radius: 18px;
                }}
            """)
            add_shadow(card, color=QColor(color), radius=15, offset=4)
            card_layout = QVBoxLayout(card)
            card_layout.setAlignment(Qt.AlignCenter)
            card_layout.setSpacing(4)
            
            title_lbl = QLabel(title)
            title_lbl.setAlignment(Qt.AlignCenter)
            title_lbl.setStyleSheet(f"font-size: 13px; color: {color}; font-weight: 600; background: transparent;")
            card_layout.addWidget(title_lbl)
            
            value_lbl = QLabel("0")
            value_lbl.setAlignment(Qt.AlignCenter)
            value_lbl.setStyleSheet(f"font-size: 24px; font-weight: 900; color: {color}; background: transparent;")
            card_layout.addWidget(value_lbl)
            
            setattr(self, key, value_lbl)
            self.report_cards[key] = value_lbl
            cards_layout.addWidget(card)
        
        layout.addLayout(cards_layout)
        
        # Management buttons row
        mgmt_layout = QHBoxLayout()
        mgmt_layout.setSpacing(10)
        
        clear_btn = create_gradient_button(f"🗑️ {TEXTS[current_language]['clear_monthly_btn']}", "#e74c3c", 42)
        clear_btn.clicked.connect(self.clear_last_month)
        mgmt_layout.addWidget(clear_btn)
        
        del_loan_btn = create_gradient_button(f"❌ {TEXTS[current_language]['delete_loan_btn']}", "#f39c12", 42)
        del_loan_btn.clicked.connect(self.delete_completed_loans)
        mgmt_layout.addWidget(del_loan_btn)
        
        export_btn = create_gradient_button(f"📁 {TEXTS[current_language]['export_data']}", "#3498db", 42)
        export_btn.clicked.connect(self.export_data)
        mgmt_layout.addWidget(export_btn)
        
        layout.addLayout(mgmt_layout)
        
        # Expense details section
        details_title = QLabel(f"📋 {TEXTS[current_language]['expense_details']}")
        details_title.setStyleSheet("font-size: 16px; font-weight: bold; margin-top: 12px;")
        layout.addWidget(details_title)
        
        self.details_scroll = QScrollArea()
        self.details_scroll.setWidgetResizable(True)
        self.details_scroll.setMinimumHeight(200)
        
        self.details_container = create_glass_card(16)
        self.details_layout = QVBoxLayout(self.details_container)
        self.details_layout.setSpacing(8)
        self.details_layout.setContentsMargins(16, 16, 16, 16)
        self.details_scroll.setWidget(self.details_container)
        layout.addWidget(self.details_scroll)
        
        # Transactions table section
        transactions_title = QLabel(f"📋 {TEXTS[current_language]['transactions_list']}")
        transactions_title.setStyleSheet("font-size: 16px; font-weight: bold; margin-top: 12px;")
        layout.addWidget(transactions_title)
        
        self.transactions_table = QTableWidget()
        self.transactions_table.setColumnCount(5)
        self.transactions_table.setHorizontalHeaderLabels([
            TEXTS[current_language]["type"],
            TEXTS[current_language]["amount"],
            f"{TEXTS[current_language]['category']}/{TEXTS[current_language]['description']}",
            TEXTS[current_language]["date"],
            TEXTS[current_language]["actions"]
        ])
        self.transactions_table.horizontalHeader().setSectionResizeMode(QHeaderView.Stretch)
        self.transactions_table.setAlternatingRowColors(True)
        self.transactions_table.setEditTriggers(QTableWidget.NoEditTriggers)
        self.transactions_table.setSelectionBehavior(QTableWidget.SelectRows)
        layout.addWidget(self.transactions_table)
        
        return widget
    
    def create_currency_ui(self):
        """Create the currency rates page."""
        widget = QWidget()
        layout = QVBoxLayout(widget)
        layout.setContentsMargins(8, 8, 8, 8)
        layout.setSpacing(12)
        
        # Header with source info and refresh button
        header_row = QHBoxLayout()
        source_lbl = QLabel("📡  " + tr3("منبع: tgju.org — قیمت روز به تومان", "Source: tgju.org — daily prices in Toman", "来源：tgju.org — 今日土曼价格"))
        source_lbl.setObjectName("currency_source_lbl")
        colors = ThemeManager.get_colors()
        source_lbl.setStyleSheet(f"font-size: 12px; color: {colors['text_secondary']}; padding: 4px 10px;")
        header_row.addWidget(source_lbl)
        header_row.addStretch()
        
        refresh_btn = create_gradient_button(f"🔄 {TEXTS[current_language]['refresh_rates']}", colors['success'], 42)
        refresh_btn.setFixedWidth(200)
        refresh_btn.clicked.connect(self.refresh_currency)
        header_row.addWidget(refresh_btn)
        layout.addLayout(header_row)
        
        # Currency table
        self.currency_table = QTableWidget()
        self.currency_table.setColumnCount(4)
        headers_fa = ["کد ارز", "نام ارز", "قیمت به تومان", "آخرین بروزرسانی"]
        headers_en = ["Code", "Currency Name", "Price (Toman)", "Last Updated"]
        headers_zh = ["代码", "货币名称", "价格（土曼）", "最后更新"]
        hdrs = {"fa": headers_fa, "en": headers_en, "zh": headers_zh}.get(current_language, headers_en)
        self.currency_table.setHorizontalHeaderLabels(hdrs)
        self.currency_table.horizontalHeader().setSectionResizeMode(QHeaderView.Stretch)
        self.currency_table.setAlternatingRowColors(True)
        self.currency_table.setSelectionBehavior(QTableWidget.SelectRows)
        self.currency_table.setEditTriggers(QTableWidget.NoEditTriggers)
        self.currency_table.setSelectionMode(QTableWidget.SingleSelection)
        self.currency_table.verticalHeader().setVisible(False)
        self.currency_table.setShowGrid(False)
        layout.addWidget(self.currency_table)
        
        return widget
    
    def create_analysis_ui(self):
        """Create the financial analysis page with scrollable content."""
        widget = QWidget()
        layout = QVBoxLayout(widget)
        layout.setContentsMargins(8, 8, 8, 8)
        
        self.analysis_scroll = QScrollArea()
        self.analysis_scroll.setWidgetResizable(True)
        self.analysis_scroll.setFrameShape(QFrame.NoFrame)
        self.analysis_scroll.setStyleSheet("background: transparent; border: none;")
        self.analysis_container = QWidget()
        self.analysis_container.setObjectName("analysisContainer")
        self.analysis_layout = QVBoxLayout(self.analysis_container)
        self.analysis_layout.setSpacing(15)
        self.analysis_layout.setContentsMargins(4, 4, 4, 4)
        self.analysis_scroll.setWidget(self.analysis_container)
        layout.addWidget(self.analysis_scroll)
        
        return widget
    
    def create_goal_ui(self):
        """Create the financial goal setting and tracking page."""
        widget = QWidget()
        layout = QVBoxLayout(widget)
        layout.setContentsMargins(8, 8, 8, 8)
        
        # Goal setting card
        set_goal_card = create_glass_card(22)
        set_goal_layout = QVBoxLayout(set_goal_card)
        set_goal_layout.setSpacing(15)
        set_goal_layout.setContentsMargins(30, 30, 30, 30)
        
        goal_title = QLabel(f"🎯 {TEXTS[current_language]['goal_title']}")
        goal_title.setStyleSheet("font-size: 22px; font-weight: bold; color: #26a269;")
        goal_title.setAlignment(Qt.AlignCenter)
        set_goal_layout.addWidget(goal_title)
        self.goal_title_lbl = goal_title
        
        form_layout = QFormLayout()
        form_layout.setSpacing(15)
        self.goal_form_layout = form_layout
        
        self.goal_subject_page = QLineEdit()
        self.goal_subject_page.setPlaceholderText(TEXTS[current_language]["goal_subject"])
        self.goal_subject_page.setMinimumHeight(45)
        form_layout.addRow(f"{TEXTS[current_language]['goal_subject']}:", self.goal_subject_page)
        
        self.goal_amount_page = QLineEdit()
        self.goal_amount_page.setPlaceholderText(TEXTS[current_language]["goal_amount"])
        self.goal_amount_page.setMinimumHeight(45)
        form_layout.addRow(f"{TEXTS[current_language]['goal_amount']}:", self.goal_amount_page)
        
        set_goal_btn = create_gradient_button(f"🎯 {TEXTS[current_language]['set_goal']}", "#26a269", 50)
        set_goal_btn.clicked.connect(self.set_goal_page)
        self.goal_set_btn = set_goal_btn
        
        set_goal_layout.addLayout(form_layout)
        set_goal_layout.addWidget(set_goal_btn)
        
        layout.addWidget(set_goal_card)
        
        # Goal progress display card
        self.goal_progress_page_card = create_glass_card(22)
        self.goal_progress_page_layout = QVBoxLayout(self.goal_progress_page_card)
        self.goal_progress_page_layout.setContentsMargins(30, 30, 30, 30)
        layout.addWidget(self.goal_progress_page_card)
        
        return widget
    
    def create_personality_ui(self):
        """Create the financial personality analysis page."""
        widget = QWidget()
        layout = QVBoxLayout(widget)
        layout.setContentsMargins(8, 8, 8, 8)
        
        personality_card = create_glass_card(22)
        personality_layout = QVBoxLayout(personality_card)
        personality_layout.setSpacing(20)
        personality_layout.setContentsMargins(40, 40, 40, 40)
        
        self.personality_title = QLabel(f"🧠 {TEXTS[current_language]['personality_title']}")
        self.personality_title.setStyleSheet("font-size: 24px; font-weight: bold; color: #3498db;")
        self.personality_title.setAlignment(Qt.AlignCenter)
        personality_layout.addWidget(self.personality_title)
        
        self.personality_name = QLabel("")
        self.personality_name.setStyleSheet("font-size: 28px; font-weight: bold; color: #f39c12;")
        self.personality_name.setAlignment(Qt.AlignCenter)
        personality_layout.addWidget(self.personality_name)
        
        self.personality_desc = QLabel("")
        self.personality_desc.setStyleSheet("font-size: 14px;")
        self.personality_desc.setWordWrap(True)
        self.personality_desc.setAlignment(Qt.AlignCenter)
        personality_layout.addWidget(self.personality_desc)
        
        layout.addWidget(personality_card)
        
        return widget
    
    # ---------------------------- DATA UPDATE METHODS ----------------------------
    def update_all(self):
        """Refresh all displayed data (stats, charts, goals, personality)."""
        data = self.db.get_user_financial_data(self.user_id)
        
        # Update stats cards
        self.lbl_income.setText(f"{data['total_income']:,.0f}")
        self.lbl_expense.setText(f"{data['total_expense']:,.0f}")
        self.lbl_loan.setText(f"{data['total_monthly_payment']:,.0f}")
        self.lbl_balance.setText(f"{data['balance']:,.0f}")
        
        # Update expense details list
        while self.details_layout.count():
            child = self.details_layout.takeAt(0)
            if child.widget():
                child.widget().deleteLater()
        
        colors = ThemeManager.get_colors()
        if data['expenses_by_category']:
            for cat, amt in data['expenses_by_category'].items():
                lbl = QLabel(f"• {cat}: {amt:,.0f}")
                lbl.setStyleSheet(f"padding: 8px 12px; font-size: 13px; color: {colors['text']};")
                self.details_layout.addWidget(lbl)
        else:
            no_data = QLabel(TEXTS[current_language]["no_expense_data"])
            no_data.setStyleSheet(f"padding: 20px; text-align: center; color: {colors['text_secondary']};")
            self.details_layout.addWidget(no_data)
        
        self.details_layout.addStretch()
        
        # Refresh chart if on charts page
        if self.stack.currentWidget() == self.charts_widget:
            self.draw_chart(self.current_chart)
        
        # Update goal and personality displays
        self.update_goal_ui(self.goal_progress_page_layout)
        self.update_personality_ui()
        self.update_report_data()
    
    def update_analysis_ui(self, analysis):
        """Update the financial analysis page with current data."""
        # Clear existing content
        for i in reversed(range(self.analysis_layout.count())):
            widget = self.analysis_layout.itemAt(i).widget()
            if widget:
                widget.deleteLater()
        
        colors = ThemeManager.get_colors()
        
        # Show message if no data
        if not analysis["has_data"]:
            no_data_label = QLabel(TEXTS[current_language]["no_data"])
            no_data_label.setStyleSheet(f"padding: 40px; text-align: center; color: {colors['text_secondary']}; background: transparent;")
            no_data_label.setAlignment(Qt.AlignCenter)
            self.analysis_layout.addWidget(no_data_label)
            return
        
        # ----- Health Score Card -----
        score_card = create_glass_card(16)
        score_layout = QVBoxLayout(score_card)
        
        score_title = QLabel(TEXTS[current_language]["financial_health_score"])
        score_title.setStyleSheet("font-size: 18px; font-weight: bold;")
        score_title.setAlignment(Qt.AlignCenter)
        score_layout.addWidget(score_title)
        
        score = analysis["financial_health_score"]
        if score >= 80:
            color = "#26a269"
            emoji = "⭐"
        elif score >= 60:
            color = "#f39c12"
            emoji = "👍"
        else:
            color = "#e74c3c"
            emoji = "⚠️"
        
        score_value = QLabel(f"{emoji} {score}/100")
        score_value.setStyleSheet(f"font-size: 42px; font-weight: bold; color: {color};")
        score_value.setAlignment(Qt.AlignCenter)
        score_layout.addWidget(score_value)
        
        status_label = QLabel(analysis["status"])
        status_label.setStyleSheet(f"font-size: 16px; color: {color};")
        status_label.setAlignment(Qt.AlignCenter)
        score_layout.addWidget(status_label)
        
        progress_bar = QProgressBar()
        progress_bar.setRange(0, 100)
        progress_bar.setValue(score)
        progress_bar.setFixedHeight(15)
        progress_bar.setFormat(f"{score}%")
        score_layout.addWidget(progress_bar)
        
        self.analysis_layout.addWidget(score_card)
        
        # ----- Statistics Card -----
        stats_card = create_glass_card(16)
        stats_layout = QGridLayout(stats_card)
        stats_layout.setSpacing(12)
        
        stats_data = [
            (f"{TEXTS[current_language]['total_income_this_month']}:", f"{analysis['total_income_this_month']:,.0f}"),
            (f"{TEXTS[current_language]['total_expense_this_month']}:", f"{analysis['total_expense_this_month']:,.0f}"),
            (f"{TEXTS[current_language]['total_income_last_month']}:", f"{analysis['total_income_last_month']:,.0f}"),
            (f"{TEXTS[current_language]['total_expense_last_month']}:", f"{analysis['total_expense_last_month']:,.0f}"),
            (f"{TEXTS[current_language]['savings_rate']}:", f"{analysis['savings_rate']:.1f}%"),
            (f"{TEXTS[current_language]['avg_monthly_spend']}:", f"{analysis['average_monthly_expense']:,.0f}"),
            (f"{TEXTS[current_language]['income_growth']}:", f"{analysis['income_growth']:+.1f}%"),
            (f"{TEXTS[current_language]['expense_growth']}:", f"{analysis['expense_growth']:+.1f}%"),
        ]
        
        for i, (label, value) in enumerate(stats_data):
            lbl = QLabel(label)
            lbl.setStyleSheet("font-weight: bold;")
            val_lbl = QLabel(value)
            # Color code growth indicators
            if "رشد" in label or "Growth" in label or "增长" in label:
                if "درآمد" in label or "Income" in label or "收入" in label:
                    if analysis["income_growth"] >= 0:
                        val_lbl.setStyleSheet(f"color: {colors['success']};")
                    else:
                        val_lbl.setStyleSheet(f"color: {colors['danger']};")
                else:
                    if analysis["expense_growth"] <= 0:
                        val_lbl.setStyleSheet(f"color: {colors['success']};")
                    else:
                        val_lbl.setStyleSheet(f"color: {colors['danger']};")
            stats_layout.addWidget(lbl, i, 0)
            stats_layout.addWidget(val_lbl, i, 1)
        
        self.analysis_layout.addWidget(stats_card)
        
        # ----- Top Spending Category Card -----
        if analysis["top_spending_category"] != "ندارد" and analysis["top_spending_category"] != "None":
            top_card = create_glass_card(16)
            top_text = QLabel(f"🏷️ {TEXTS[current_language]['top_spending_category']}: {analysis['top_spending_category']} ({analysis['top_spending_amount']:,.0f})")
            top_text.setStyleSheet("font-size: 14px;")
            top_text.setAlignment(Qt.AlignCenter)
            top_layout = QVBoxLayout(top_card)
            top_layout.addWidget(top_text)
            self.analysis_layout.addWidget(top_card)
        
        # ----- Recommendations Card -----
        if analysis["recommendations"]:
            rec_card = create_glass_card(16)
            rec_title = QLabel(f"💡 {TEXTS[current_language]['recommendations']}")
            rec_title.setStyleSheet("font-size: 16px; font-weight: bold; color: #f39c12;")
            rec_title.setAlignment(Qt.AlignCenter)
            
            rec_layout = QVBoxLayout(rec_card)
            rec_layout.addWidget(rec_title)
            
            for rec in analysis["recommendations"]:
                rec_label = QLabel(f"• {rec}")
                rec_label.setWordWrap(True)
                rec_label.setStyleSheet("padding: 5px;")
                rec_layout.addWidget(rec_label)
            
            self.analysis_layout.addWidget(rec_card)
        
        self.analysis_layout.addStretch()
    
    def update_currency_table(self):
        """Update the currency rates table with latest data."""
        rates = self.currency_manager.toman_rates
        if not rates:
            self.currency_table.setRowCount(1)
            loading_item = QTableWidgetItem(TEXTS[current_language]["loading"])
            loading_item.setFlags(Qt.ItemIsEnabled)
            self.currency_table.setItem(0, 0, loading_item)
            return
        
        self.currency_table.setRowCount(len(rates))
        colors = ThemeManager.get_colors()
        
        for row, (code, (name_fa, name_en, name_zh, price_toman)) in enumerate(sorted(rates.items())):
            flag = currency_flags.get(code, "🏳️")
            
            # Currency code column
            code_item = QTableWidgetItem(code)
            code_item.setTextAlignment(Qt.AlignCenter)
            code_item.setFont(QFont("Segoe UI", 12, QFont.Bold))
            code_item.setFlags(Qt.ItemIsEnabled | Qt.ItemIsSelectable)
            self.currency_table.setItem(row, 0, code_item)
            
            # Currency name column (with flag)
            name = tr3(name_fa, name_en, name_zh)
            display_name = f"{flag} {name}"
            name_item = QTableWidgetItem(display_name)
            name_item.setFlags(Qt.ItemIsEnabled | Qt.ItemIsSelectable)
            self.currency_table.setItem(row, 1, name_item)
            
            # Price column
            price_str = f"{price_toman:,} " + tr3("تومان", "Toman", "土曼")
            price_item = QTableWidgetItem(price_str)
            price_item.setTextAlignment(Qt.AlignCenter)
            price_item.setFont(QFont("Segoe UI", 11, QFont.Bold))
            price_item.setForeground(QColor(colors['success']))
            price_item.setFlags(Qt.ItemIsEnabled | Qt.ItemIsSelectable)
            self.currency_table.setItem(row, 2, price_item)
            
            # Last update column
            if self.currency_manager.last_update:
                date_text = self.currency_manager.last_update.strftime("%Y-%m-%d %H:%M")
            else:
                date_text = TEXTS[current_language]["loading"]
            date_item = QTableWidgetItem(date_text)
            date_item.setTextAlignment(Qt.AlignCenter)
            date_item.setFlags(Qt.ItemIsEnabled | Qt.ItemIsSelectable)
            self.currency_table.setItem(row, 3, date_item)
    
    def update_report_data(self):
        """Update the transactions table in the report page."""
        transactions = self.db.get_all_transactions(self.user_id, 100)
        self.transactions_table.setRowCount(len(transactions))
        
        type_map = {"income": TEXTS[current_language]["income"], 
                   "expense": TEXTS[current_language]["expense"], 
                   "loan": TEXTS[current_language]["loan"]}
        
        for row, t in enumerate(transactions):
            # Transaction type
            type_text = type_map.get(t['type'], t['type'])
            self.transactions_table.setItem(row, 0, QTableWidgetItem(type_text))
            
            # Amount
            self.transactions_table.setItem(row, 1, QTableWidgetItem(f"{t['amount']:,.0f}"))
            
            # Description/Category
            desc = t.get('category', t.get('description', '-'))
            self.transactions_table.setItem(row, 2, QTableWidgetItem(desc[:30]))
            
            # Date
            self.transactions_table.setItem(row, 3, QTableWidgetItem(t['date']))
            
            # Delete button
            delete_btn = QPushButton(TEXTS[current_language]["delete"])
            delete_btn.setFixedWidth(60)
            delete_btn.clicked.connect(lambda checked, tid=t['id'], ttype=t['type']: self.delete_transaction(tid, ttype))
            self.transactions_table.setCellWidget(row, 4, delete_btn)
    
    def update_goal_ui(self, container):
        """Update the goal display in the goals page."""
        # Clear existing content
        for i in reversed(range(container.count())):
            widget = container.itemAt(i).widget()
            if widget:
                widget.deleteLater()
        
        goal = self.db.get_user_goal(self.user_id)
        if not goal:
            no_goal_label = QLabel(f"{TEXTS[current_language]['no_data']} - {TEXTS[current_language]['set_goal']} {TEXTS[current_language]['goal']}")
            no_goal_label.setStyleSheet("padding: 40px; text-align: center;")
            no_goal_label.setAlignment(Qt.AlignCenter)
            container.addWidget(no_goal_label)
            return
        
        data = self.db.get_user_financial_data(self.user_id)
        current_savings = data['balance']
        target = goal['target_amount']
        progress = min(100, (current_savings / target) * 100) if target > 0 else 0
        
        # Goal subject
        subject_label = QLabel(f"{TEXTS[current_language]['goal_subject']}: {goal['subject']}")
        subject_label.setStyleSheet("font-size: 18px; font-weight: bold;")
        subject_label.setAlignment(Qt.AlignCenter)
        container.addWidget(subject_label)
        
        # Target amount
        target_label = QLabel(f"{TEXTS[current_language]['goal_amount']}: {target:,.0f}")
        target_label.setStyleSheet("font-size: 16px;")
        target_label.setAlignment(Qt.AlignCenter)
        container.addWidget(target_label)
        
        # Current savings
        current_label = QLabel(f"{TEXTS[current_language]['balance']}: {current_savings:,.0f}")
        current_label.setStyleSheet("font-size: 16px;")
        current_label.setAlignment(Qt.AlignCenter)
        container.addWidget(current_label)
        
        # Progress bar
        progress_bar = QProgressBar()
        progress_bar.setRange(0, 100)
        progress_bar.setValue(int(progress))
        progress_bar.setFixedHeight(20)
        progress_bar.setFormat(f"{progress:.1f}%")
        container.addWidget(progress_bar)
        
        # Progress percentage
        percent_label = QLabel(f"{TEXTS[current_language]['goal_percent']}: {progress:.1f}%")
        percent_label.setStyleSheet("font-size: 18px; font-weight: bold; color: #26a269;")
        percent_label.setAlignment(Qt.AlignCenter)
        container.addWidget(percent_label)
        
        # Achievement notification
        if current_savings >= target:
            achieved_label = QLabel(f"🎉 {TEXTS[current_language]['goal_achieved']} 🎉")
            achieved_label.setStyleSheet("font-size: 24px; font-weight: bold; color: #f39c12;")
            achieved_label.setAlignment(Qt.AlignCenter)
            container.addWidget(achieved_label)
            
            global goal_achieved_notified
            if not goal_achieved_notified:
                QMessageBox.information(self, TEXTS[current_language]["goal_title"], TEXTS[current_language]["goal_achieved"])
                self.db.mark_goal_achieved(self.user_id)
                goal_achieved_notified = True
        else:
            remaining = target - current_savings
            remaining_label = QLabel(f"{TEXTS[current_language]['goal_remaining']}: {remaining:,.0f}")
            remaining_label.setStyleSheet("font-size: 16px;")
            remaining_label.setAlignment(Qt.AlignCenter)
            container.addWidget(remaining_label)
    
    def update_personality_ui(self):
        """Update the financial personality display."""
        personality = self.analyzer.analyze_personality(self.user_id)
        
        personality_names = {
            "saver": f"💰 {TEXTS[current_language]['personality_saver']}",
            "big_spender": f"💸 {TEXTS[current_language]['personality_big_spender']}",
            "risk_taker": f"🎲 {TEXTS[current_language]['personality_risk_taker']}",
            "balanced": f"⚖️ {TEXTS[current_language]['personality_balanced']}",
            "investor": f"📈 {TEXTS[current_language]['personality_investor']}"
        }
        
        personality_descs = {
            "saver": TEXTS[current_language]["personality_saver_desc"],
            "big_spender": TEXTS[current_language]["personality_big_spender_desc"],
            "risk_taker": TEXTS[current_language]["personality_risk_taker_desc"],
            "balanced": TEXTS[current_language]["personality_balanced_desc"],
            "investor": TEXTS[current_language]["personality_investor_desc"]
        }
        
        self.personality_name.setText(personality_names.get(personality, TEXTS[current_language]["no_data"]))
        self.personality_desc.setText(personality_descs.get(personality, ""))
    
    # ---------------------------- AI CHAT INTERFACE ----------------------------
    def create_ai_chat_ui(self):
        """Create the AI assistant chat interface."""
        colors = ThemeManager.get_colors()
        widget = QWidget()
        layout = QVBoxLayout(widget)
        layout.setContentsMargins(8, 8, 8, 8)
        layout.setSpacing(10)
        
        # Header card
        header_card = create_glass_card(18)
        header_card.setFixedHeight(70)
        header_layout = QHBoxLayout(header_card)
        header_layout.setContentsMargins(20, 10, 20, 10)
        
        ai_icon_lbl = QLabel("🤖")
        ai_icon_lbl.setStyleSheet("font-size: 28px;")
        header_layout.addWidget(ai_icon_lbl)
        
        title_col = QVBoxLayout()
        ai_title = QLabel(f"🤖 {TEXTS[current_language]['ai_assistant']}")
        ai_title.setStyleSheet(f"font-size: 16px; font-weight: 800; color: {colors['purple']};")
        ai_sub = QLabel("GPT-4o • " + tr3("دستیار مالی شخصی شما", "Your personal finance advisor", "您的专属财务顾问"))
        ai_sub.setStyleSheet(f"font-size: 11px; color: {colors['text_secondary']};")
        title_col.addWidget(ai_title)
        title_col.addWidget(ai_sub)
        header_layout.addLayout(title_col)
        header_layout.addStretch()
        
        # Status indicator
        status_dot = QLabel("● " + tr3("آنلاین", "Online", "在线"))
        status_dot.setStyleSheet(f"font-size: 11px; color: {colors['success']}; font-weight: 600;")
        header_layout.addWidget(status_dot)
        
        layout.addWidget(header_card)
        
        # Chat display area
        chat_frame = create_glass_card(18)
        chat_frame_layout = QVBoxLayout(chat_frame)
        chat_frame_layout.setContentsMargins(0, 0, 0, 0)
        chat_frame_layout.setSpacing(0)
        
        self.ai_scroll = QScrollArea()
        self.ai_scroll.setWidgetResizable(True)
        self.ai_scroll.setStyleSheet(f"""
            QScrollArea {{
                background: transparent;
                border: none;
                border-radius: 18px;
            }}
        """)
        
        self.ai_chat_container = QWidget()
        self.ai_chat_container.setStyleSheet("background: transparent;")
        self.ai_chat_layout = QVBoxLayout(self.ai_chat_container)
        self.ai_chat_layout.setSpacing(12)
        self.ai_chat_layout.setContentsMargins(16, 16, 16, 16)
        self.ai_chat_layout.addStretch()
        
        self.ai_scroll.setWidget(self.ai_chat_container)
        chat_frame_layout.addWidget(self.ai_scroll)
        layout.addWidget(chat_frame, 1)
        
        # Action buttons bar
        analyze_bar = QWidget()
        analyze_layout = QHBoxLayout(analyze_bar)
        analyze_layout.setContentsMargins(0, 0, 0, 0)
        analyze_layout.setSpacing(10)
        
        analyze_btn_text = tr3("📊 تحلیل تراکنش‌های من", "📊 Analyze My Transactions", "📊 分析我的交易")
        self.analyze_btn = create_gradient_button(analyze_btn_text, colors['purple'], 44)
        self.analyze_btn.setToolTip(tr3(
            "ارسال تمام تراکنش‌ها به هوش مصنوعی برای تحلیل مالی عمیق",
            "Send all your transaction data to AI for deep financial analysis",
            "将您的所有交易数据发送给 AI 进行深度财务分析"
        ))
        self.analyze_btn.clicked.connect(self.send_transactions_to_ai)
        analyze_layout.addWidget(self.analyze_btn)
        
        clear_btn_text = tr3("🗑️ پاک کردن چت", "🗑️ Clear Chat", "🗑️ 清空聊天")
        clear_btn = QPushButton(clear_btn_text)
        clear_btn.setFixedHeight(44)
        clear_btn.setFixedWidth(150)
        clear_btn.setCursor(Qt.PointingHandCursor)
        clear_btn.setStyleSheet(f"""
            QPushButton {{
                background: qlineargradient(x1:0,y1:0,x2:1,y2:1,
                    stop:0 {colors['input_bg']}, stop:1 {colors['border']});
                border: 1px solid {colors['border_light']};
                border-radius: 22px;
                color: {colors['text_secondary']};
                font-size: 13px;
                font-weight: 600;
            }}
            QPushButton:hover {{
                background: qlineargradient(x1:0,y1:0,x2:1,y2:1,
                    stop:0 {colors['danger']}33, stop:1 {colors['danger']}11);
                border-color: {colors['danger']};
                color: {colors['danger']};
            }}
        """)
        clear_btn.clicked.connect(self.clear_ai_chat)
        analyze_layout.addWidget(clear_btn)
        
        layout.addWidget(analyze_bar)
        
        # Input area
        input_card = create_glass_card(16)
        input_card.setFixedHeight(62)
        input_layout = QHBoxLayout(input_card)
        input_layout.setContentsMargins(12, 8, 8, 8)
        input_layout.setSpacing(8)
        
        placeholder = tr3("سوال خود را بپرسید...", "Ask me anything about your finances...", "请输入您的问题...")
        self.ai_input = QLineEdit()
        self.ai_input.setPlaceholderText(placeholder)
        self.ai_input.setStyleSheet(f"""
            QLineEdit {{
                background: transparent;
                border: none;
                color: {colors['text']};
                font-size: 14px;
                padding: 4px 8px;
            }}
            QLineEdit:focus {{
                border: none;
                background: transparent;
            }}
        """)
        self.ai_input.returnPressed.connect(self.send_ai_message)
        input_layout.addWidget(self.ai_input, 1)
        
        send_btn = QPushButton(f"➤ {TEXTS[current_language]['ai_send']}")
        send_btn.setFixedHeight(44)
        send_btn.setFixedWidth(90)
        send_btn.setCursor(Qt.PointingHandCursor)
        send_btn.setStyleSheet(f"""
            QPushButton {{
                background: qlineargradient(x1:0,y1:0,x2:1,y2:0,
                    stop:0 {colors['purple']}, stop:1 {colors['info']});
                border: none;
                border-radius: 22px;
                color: white;
                font-size: 13px;
                font-weight: 700;
            }}
            QPushButton:hover {{
                background: qlineargradient(x1:0,y1:0,x2:1,y2:0,
                    stop:0 {colors['info']}, stop:1 {colors['purple']});
            }}
            QPushButton:pressed {{
                padding-top: 3px;
            }}
        """)
        send_btn.clicked.connect(self.send_ai_message)
        input_layout.addWidget(send_btn)
        
        layout.addWidget(input_card)
        
        # Add initial greeting message after a short delay
        QTimer.singleShot(300, self._add_ai_greeting)
        
        return widget
    
    def _add_ai_greeting(self):
        """Add the initial AI greeting message to the chat."""
        if current_language == "fa":
            greeting = (
                "سلام! من دستیار هوش مصنوعی مالی شما هستم که با GPT-4o کار می‌کنم. 🤖\n\n"
                "می‌توانید:\n"
                "• هر سوالی درباره بودجه‌بندی، پس‌انداز یا سرمایه‌گذاری بپرسید\n"
                "• روی دکمه «📊 تحلیل تراکنش‌های من» کلیک کنید تا تحلیل کامل هوش مصنوعی از داده‌های مالی‌تان دریافت کنید\n"
                "• توصیه‌های شخصی‌سازی‌شده بر اساس الگوی هزینه‌های خود دریافت کنید\n\n"
                "چطور می‌توانم کمکتان کنم؟ 💰"
            )
        elif current_language == "zh":
            greeting = (
                "你好！我是由 GPT-4o 驱动的专属财务 AI 助手。🤖\n\n"
                "您可以：\n"
                "• 询问任何有关预算、储蓄或投资的问题\n"
                "• 点击「📊 分析我的交易」按钮，获取对您财务数据的完整 AI 分析\n"
                "• 根据您的消费模式获取个性化建议\n\n"
                "今天有什么可以帮您的吗？💰"
            )
        else:
            greeting = (
                "Hello! I'm your personal AI financial assistant powered by GPT-4o. 🤖\n\n"
                "You can:\n"
                "• Ask me anything about budgeting, savings, or investments\n"
                "• Click 'Analyze My Transactions' for a deep AI analysis of your financial data\n"
                "• Get personalized advice based on your spending patterns\n\n"
                "How can I help you today? 💰"
            )
        
        self._add_chat_bubble(greeting, is_user=False)
    
    def _add_chat_bubble(self, text, is_user=False):
        """Add a chat bubble to the conversation display."""
        colors = ThemeManager.get_colors()
        
        bubble_row = QWidget()
        bubble_row.setStyleSheet("background: transparent;")
        
        row_layout = QHBoxLayout(bubble_row)
        row_layout.setContentsMargins(0, 0, 0, 0)
        row_layout.setSpacing(8)
        
        if is_user:
            row_layout.addStretch()
        
        bubble = QLabel(text)
        bubble.setWordWrap(True)
        bubble.setTextFormat(Qt.PlainText)
        bubble.setMaximumWidth(520)
        
        if is_user:
            bubble.setStyleSheet(f"""
                QLabel {{
                    background: {colors['accent']};
                    color: white;
                    border-radius: 18px;
                    padding: 14px;
                    font-size: 13px;
                }}
            """)
        else:
            bubble.setStyleSheet(f"""
                QLabel {{
                    background: {colors['chat_ai_bg']};
                    color: {colors['text']};
                    border-radius: 18px;
                    padding: 14px;
                    font-size: 13px;
                    border: 1px solid {colors['border_light']};
                }}
            """)
        
        row_layout.addWidget(bubble)
        
        if not is_user:
            row_layout.addStretch()
        
        # Insert before the stretch at the end
        count = self.ai_chat_layout.count()
        self.ai_chat_layout.insertWidget(count - 1, bubble_row)
        
        # Auto-scroll to bottom
        QTimer.singleShot(
            50,
            lambda: self.ai_scroll.verticalScrollBar().setValue(
                self.ai_scroll.verticalScrollBar().maximum()
            )
        )
    
    def _add_typing_indicator(self):
        """Add a typing indicator to show AI is thinking."""
        colors = ThemeManager.get_colors()
        
        self._typing_widget = QWidget()
        self._typing_widget.setStyleSheet("background: transparent;")
        
        row_layout = QHBoxLayout(self._typing_widget)
        row_layout.setContentsMargins(0, 0, 0, 0)
        
        icon_lbl = QLabel("🤖")
        icon_lbl.setFixedSize(32, 32)
        icon_lbl.setAlignment(Qt.AlignCenter)
        icon_lbl.setStyleSheet(f"""
            background: qlineargradient(
                x1:0,y1:0,x2:1,y2:1,
                stop:0 {colors['purple']},
                stop:1 {colors['info']}
            );
            border-radius: 16px;
            font-size: 16px;
        """)
        
        row_layout.addWidget(icon_lbl)
        
        typing_lbl = QLabel("AI is thinking  ●  ●  ●")
        typing_lbl.setStyleSheet(f"""
            color: {colors['text_secondary']};
            font-size: 13px;
            padding: 10px 16px;
            background: {colors['chat_ai_bg']};
            border-radius: 18px;
            border-bottom-left-radius: 4px;
            border: 1px solid {colors['border_light']};
        """)
        
        row_layout.addWidget(typing_lbl)
        row_layout.addStretch()
        
        count = self.ai_chat_layout.count()
        self.ai_chat_layout.insertWidget(count - 1, self._typing_widget)
        
        QTimer.singleShot(
            50,
            lambda: self.ai_scroll.verticalScrollBar().setValue(
                self.ai_scroll.verticalScrollBar().maximum()
            )
        )
    
    def _remove_typing_indicator(self):
        """Remove the typing indicator from the chat."""
        if hasattr(self, '_typing_widget') and self._typing_widget:
            self._typing_widget.deleteLater()
            self._typing_widget = None
    
    def send_ai_message(self):
        """Send a user message to the AI and display the response."""
        text = self.ai_input.text().strip()
        if not text:
            return
        
        self.ai_input.clear()
        self._add_chat_bubble(text, is_user=True)
        self._add_typing_indicator()
        self.ai_input.setEnabled(False)
        QApplication.processEvents()
        
        # Language instruction for AI
        lang_instruction = tr3(
            "پاسخ‌ها را فقط به فارسی بده.",
            "Reply only in English.",
            "请仅用中文回答。"
        )
        
        system = (
            "You are a helpful personal financial assistant embedded in the PyCash app. "
            "Answer clearly and briefly. "
            f"{lang_instruction}"
        )
        
        msgs = [{"role": "user", "content": text}]
        
        try:
            reply = call_gapgpt(msgs, system_prompt=system, max_tokens=700)
            self._on_ai_reply(reply)
        except Exception as e:
            err = tr3(
                f"⚠️ خطا در اتصال AI: {str(e)}",
                f"⚠️ AI connection error: {str(e)}",
                f"⚠️ AI 连接错误：{str(e)}"
            )
            self._on_ai_reply(err)
    
    def _on_ai_reply(self, text):
        """Handle AI response and update UI."""
        self._remove_typing_indicator()
        self._add_chat_bubble(str(text), is_user=False)
        self.ai_input.setEnabled(True)
        self.ai_chat_layout.update()
        self.ai_chat_layout.activate()
        self.ai_scroll.verticalScrollBar().setValue(self.ai_scroll.verticalScrollBar().maximum())
    
    def send_transactions_to_ai(self):
        """Send all user transactions to AI for comprehensive financial analysis."""
        self.analyze_btn.setEnabled(False)
        
        # Set button text to loading state
        self.analyze_btn.setText(tr3("⏳ در حال تحلیل...", "⏳ Analyzing...", "⏳ 分析中..."))
        user_msg = tr3(
            "لطفاً همه تراکنش‌های من را تحلیل کن و بینش‌های مالی، الگوهای هزینه و توصیه‌های عملی ارائه بده.",
            "Please analyze all my transactions and give me financial insights, spending patterns, and actionable recommendations.",
            "请分析我所有的交易，并提供财务洞察、消费模式和可执行的建议。"
        )
        
        self._add_chat_bubble(user_msg, is_user=True)
        self._add_typing_indicator()
        
        # Gather transaction data
        data = self.db.get_all_transactions(self.user_id, limit=500)
        incomes = self.db.get_all_incomes(self.user_id)
        expenses = self.db.get_all_expenses(self.user_id)
        loans = self.db.get_all_loans(self.user_id)
        
        if not data:
            self._remove_typing_indicator()
            no_data_msg = tr3(
                "هنوز هیچ تراکنشی در حساب شما وجود ندارد. ابتدا درآمد، هزینه یا وام ثبت کنید، سپس می‌توانم تحلیل کنم!",
                "No transactions found yet. Please add some income, expenses, or loans first!",
                "您的账户中还没有任何交易记录。请先添加一些收入、支出或贷款，然后我才能进行分析！"
            )
            self._add_chat_bubble(no_data_msg, is_user=False)
            self.analyze_btn.setEnabled(True)
            btn_text = tr3("📊 تحلیل تراکنش‌های من", "📊 Analyze My Transactions", "📊 分析我的交易")
            self.analyze_btn.setText(btn_text)
            return
        
        # Calculate summary statistics
        total_income = sum(i['amount'] for i in incomes)
        total_expense = sum(e['amount'] for e in expenses)
        categories = {}
        for e in expenses:
            cat = e.get('category', 'Other')
            categories[cat] = categories.get(cat, 0) + e['amount']
        
        lang_instruction = tr3("پاسخ را کاملاً به فارسی بنویس.", "Reply in English.", "请完全用中文回答。")
        
        # Build analysis prompt
        prompt = f"""Analyze this PyCash user's financial data:

INCOME: {len(incomes)} records, Total: {total_income:,.0f}
EXPENSES: {len(expenses)} records, Total: {total_expense:,.0f}
Categories: {json.dumps({k: round(v) for k,v in categories.items()}, ensure_ascii=False)}
LOANS: {len(loans)} active, Details: {json.dumps([{{'name': l.get('name',''), 'amount': l['amount'], 'monthly': l['monthly_payment'], 'months_left': l['remaining_months']}} for l in loans], ensure_ascii=False)}
BALANCE: {total_income - total_expense:,.0f}
SAVINGS RATE: {((total_income - total_expense) / total_income * 100) if total_income > 0 else 0:.1f}%

Provide:
1. 📊 Financial Health Score (0-100) and status
2. 💡 Top 3-4 key insights from the data  
3. ⚠️ Risk areas and concerns
4. ✅ 3-5 specific action items with concrete steps
5. 🎯 Future goal recommendations

{lang_instruction} Use the actual numbers. Be encouraging but honest."""
        
        system = tr3(
            "شما یک مشاور مالی متخصص هستید. تحلیل کاربردی و عملی ارائه دهید.",
            "You are an expert financial advisor. Provide clear, actionable insights.",
            "您是一位专业的财务顾问，请提供清晰且可执行的见解。"
        )
        
        msgs = [{"role": "user", "content": prompt}]
        
        # Make API call in background thread
        def call_api():
            try:
                reply = call_gapgpt(msgs, system_prompt=system, max_tokens=1000)
                QTimer.singleShot(0, lambda: self._on_analysis_reply(reply))
            except Exception as e:
                err_msg = tr3(
                    f"⚠️ خطا در اتصال: {str(e)}",
                    f"⚠️ Analysis failed: {str(e)}",
                    f"⚠️ 分析失败：{str(e)}"
                )
                QTimer.singleShot(0, lambda: self._on_analysis_reply(err_msg))
        
        threading.Thread(target=call_api, daemon=True).start()
    
    def _on_analysis_reply(self, text):
        """Handle the AI analysis response."""
        self._remove_typing_indicator()
        self._add_chat_bubble(text, is_user=False)
        self.analyze_btn.setEnabled(True)
        btn_text = tr3("📊 تحلیل تراکنش‌های من", "📊 Analyze My Transactions", "📊 分析我的交易")
        self.analyze_btn.setText(btn_text)
    
    def clear_ai_chat(self):
        """Clear all messages from the AI chat."""
        while self.ai_chat_layout.count() > 1:
            item = self.ai_chat_layout.takeAt(0)
            if item.widget():
                item.widget().deleteLater()
        
        QTimer.singleShot(300, self._add_ai_greeting)
    
    # ---------------------------- TRANSACTION HANDLERS ----------------------------
    def add_income(self):
        """Add an income record."""
        try:
            amount = parse_formatted_number(self.inc_amount.text().strip())
            description = self.inc_desc.text().strip()
            self.db.add_income(self.user_id, amount, description)
            self.show_toast(f"✅ {TEXTS[current_language]['success_income']}")
            self.inc_amount.clear()
            self.inc_desc.clear()
            self.update_all()
            self.update_analysis()
        except ValueError:
            QMessageBox.warning(self, TEXTS[current_language]["error"], TEXTS[current_language]["error_amount"])
    
    def add_expense(self):
        """Add an expense record."""
        try:
            amount = parse_formatted_number(self.exp_amount.text().strip())
            category = self.exp_cat.text().strip()
            if not category:
                QMessageBox.warning(self, TEXTS[current_language]["error"], TEXTS[current_language]["error_category"])
                return
            description = self.exp_desc.text().strip()
            self.db.add_expense(self.user_id, amount, category, description)
            self.show_toast(f"✅ {TEXTS[current_language]['success_expense']}")
            self.exp_amount.clear()
            self.exp_cat.clear()
            self.exp_desc.clear()
            self.update_all()
            self.update_analysis()
        except ValueError:
            QMessageBox.warning(self, TEXTS[current_language]["error"], TEXTS[current_language]["error_amount"])
    
    def add_loan(self):
        """Add a loan record."""
        try:
            name = self.loan_name.text().strip()
            amount = parse_formatted_number(self.loan_amount.text().strip())
            monthly = parse_formatted_number(self.loan_monthly.text().strip())
            months = int(self.loan_months.text().strip())
            
            if months <= 0:
                QMessageBox.warning(self, TEXTS[current_language]["error"], 
                                   f"{TEXTS[current_language]['remaining_months_placeholder']} {TEXTS[current_language]['error_amount']}")
                return
            
            self.db.add_loan(self.user_id, amount, monthly, months, name)
            self.show_toast(f"✅ {TEXTS[current_language]['success_loan']}")
            self.loan_name.clear()
            self.loan_amount.clear()
            self.loan_monthly.clear()
            self.loan_months.clear()
            self.update_all()
            self.update_analysis()
        except ValueError:
            QMessageBox.warning(self, TEXTS[current_language]["error"], TEXTS[current_language]["error_amount"])
    
    def delete_transaction(self, transaction_id, transaction_type):
        """Delete a transaction after user confirmation."""
        type_map = {"income": TEXTS[current_language]["income"], 
                   "expense": TEXTS[current_language]["expense"], 
                   "loan": TEXTS[current_language]["loan"]}
        type_text = type_map.get(transaction_type, transaction_type)
        
        reply = QMessageBox.question(self, TEXTS[current_language]["confirm"], 
            tr3(f"آیا از حذف این {type_text} اطمینان دارید؟",
                f"Are you sure you want to delete this {type_text}?",
                f"确定要删除此{type_text}吗？"),
            QMessageBox.Yes | QMessageBox.No)
        
        if reply == QMessageBox.Yes:
            if transaction_type == "income":
                self.db.delete_income(transaction_id, self.user_id)
            elif transaction_type == "expense":
                self.db.delete_expense(transaction_id, self.user_id)
            elif transaction_type == "loan":
                self.db.delete_loan(transaction_id, self.user_id)
            
            self.show_toast(tr3(f"{type_text} حذف شد", f"{type_text} deleted", f"{type_text}已删除"))
            self.update_all()
            self.update_analysis()
            self.update_report_data()
    
    def show_toast(self, message):
        """Display a temporary notification toast."""
        toast = QLabel(message, self)
        colors = ThemeManager.get_colors()
        toast.setStyleSheet(f"""
            background-color: {colors['success']};
            color: white;
            padding: 12px 24px;
            border-radius: 25px;
            font-size: 14px;
            font-weight: bold;
        """)
        toast.setAlignment(Qt.AlignCenter)
        toast.adjustSize()
        
        x = self.width() // 2 - toast.width() // 2
        y = self.height() - 80
        toast.move(x, y)
        toast.raise_()
        toast.show()
        
        QTimer.singleShot(2000, toast.close)
    
    # ---------------------------- UI NAVIGATION METHODS ----------------------------
    def toggle_language(self):
        """Cycle between Persian, English and Chinese languages."""
        global current_language
        next_index = (LANGUAGE_CYCLE.index(current_language) + 1) % len(LANGUAGE_CYCLE)
        current_language = LANGUAGE_CYCLE[next_index]
        self.lang_btn.setText(LANGUAGE_FLAGS[current_language])
        
        # Update UI text throughout the application
        self.setWindowTitle(TEXTS[current_language]["title"])
        
        # Update sidebar buttons
        sidebar_texts = [
            TEXTS[current_language]["transactions"],
            TEXTS[current_language]["charts"],
            TEXTS[current_language]["report"],
            TEXTS[current_language]["currency_rates"],
            TEXTS[current_language]["analysis"],
            TEXTS[current_language]["goal"],
            TEXTS[current_language]["personality"],
            TEXTS[current_language]["ai_assistant"]
        ]
        for i, btn in enumerate(self.sidebar_btns):
            if i < len(sidebar_texts):
                icon = btn.text().split()[0] if btn.text().split() else "💰"
                btn.setText(f"  {icon}  {sidebar_texts[i]}")
        
        # Update logout button
        logout_btn = self.sidebar.layout().itemAt(self.sidebar.layout().count() - 1).widget()
        if logout_btn:
            icon = logout_btn.text().split()[0] if logout_btn.text().split() else "🚪"
            logout_btn.setText(f"  {icon}  {TEXTS[current_language]['logout_btn']}")
        
        # Update page title
        current_index = self.stack.currentIndex()
        page_titles = [
            TEXTS[current_language]["transactions"],
            TEXTS[current_language]["charts"],
            TEXTS[current_language]["report"],
            TEXTS[current_language]["currency_rates"],
            TEXTS[current_language]["analysis"],
            TEXTS[current_language]["goal"],
            TEXTS[current_language]["personality"]
        ]
        if current_index < len(page_titles):
            self.title_label.setText(page_titles[current_index])
        
        # Update tooltips
        self.toggle_btn.setToolTip(TEXTS[current_language]["sidebar_toggle"])
        self.lang_btn.setToolTip(TEXTS[current_language]["language"])
        
        # Update chart buttons
        if hasattr(self, 'btn1') and self.btn1:
            self.btn1.setText(f"📊 {TEXTS[current_language]['chart_comparison']}")
            self.btn2.setText(f"🥧 {TEXTS[current_language]['chart_distribution']}")
            self.btn3.setText(f"⚖️ {TEXTS[current_language]['chart_financial']}")
        
        # Update UI text in various pages
        self.update_report_page_texts()
        self.update_currency_headers()
        self.update_goal_page_texts()
        if hasattr(self, 'personality_title') and self.personality_title:
            self.personality_title.setText(f"🧠 {TEXTS[current_language]['personality_title']}")
        self.update_transactions_page_texts()
        
        # Refresh data displays
        self.update_currency_table()
        self.update_all()
        self.update_analysis()
    
    def toggle_sidebar(self):
        """Show or hide the sidebar menu."""
        self.sidebar_visible = not self.sidebar_visible
        if self.sidebar_visible:
            self.sidebar.setFixedWidth(self.sidebar_width)
            self.toggle_btn.setText("☰")
        else:
            self.sidebar.setFixedWidth(0)
            self.toggle_btn.setText("☷")
    
    def change_currency(self, index):
        """Change the display currency (for future implementation)."""
        code = list(currency_info.keys())[index]
        self.current_currency_code = code
        self.update_all()
    
    def toggle_theme(self):
        """Switch between light and dark themes."""
        ThemeManager.toggle()
        colors = ThemeManager.get_colors()
        
        if ThemeManager.current_theme == "dark":
            self.theme_btn.setText("☀️")
        else:
            self.theme_btn.setText("🌙")
        
        self.apply_stylesheet()
        
        # Update sidebar style
        self.sidebar.setStyleSheet(f"""
            QFrame#sidebar {{
                background-color: {colors['sidebar']};
                border: 1px solid {colors['border']};
                border-radius: 20px;
            }}
        """)
        
        # Update top bar style
        top_bar = self.findChild(QFrame, "topbar")
        if top_bar:
            top_bar.setStyleSheet(f"""
                QFrame#topbar {{
                    background-color: {colors['topbar']};
                    border: 1px solid {colors['border']};
                    border-radius: 20px;
                }}
            """)
        
        # Update sidebar buttons
        for btn in self.sidebar_btns:
            btn.setStyleSheet(f"""
                QPushButton {{
                    background: transparent;
                    border: none;
                    border-radius: 14px;
                    color: {colors['text']};
                    font-size: 14px;
                    font-weight: 500;
                    text-align: left;
                    padding-left: 10px;
                }}
                QPushButton:hover {{
                    background-color: {colors['hover_bg']};
                    color: #26a269;
                }}
            """)
        
        # Update user label
        self.user_label.setStyleSheet(f"""
            background-color: {colors['hover_bg']};
            padding: 8px 20px;
            border-radius: 25px;
            font-weight: bold;
            font-size: 13px;
            color: {colors['text']};
        """)
        
        # Update buttons
        self.theme_btn.setStyleSheet(f"""
            QPushButton {{
                background: {colors['input_bg']};
                border: 1px solid {colors['border']};
                border-radius: 22px;
                font-size: 20px;
                color: {colors['text']};
            }}
            QPushButton:hover {{
                background: {colors['hover_bg']};
            }}
        """)
        
        self.toggle_btn.setStyleSheet(f"""
            QPushButton {{
                background: {colors['input_bg']};
                border: 1px solid {colors['border']};
                border-radius: 22px;
                font-size: 20px;
                color: {colors['text']};
            }}
            QPushButton:hover {{
                background: {colors['hover_bg']};
            }}
        """)
        
        self.lang_btn.setStyleSheet(f"""
            QPushButton {{
                background: {colors['input_bg']};
                border: 1px solid {colors['border']};
                border-radius: 22px;
                font-size: 18px;
            }}
            QPushButton:hover {{
                background: {colors['hover_bg']};
            }}
        """)
        
        # Refresh displays
        self.update_all()
        if self.stack.currentWidget() == self.charts_widget:
            self.draw_chart(self.current_chart)
    
    # ---------------------------- PAGE NAVIGATION ----------------------------
    def show_transactions(self):
        self.stack.setCurrentWidget(self.transactions_widget)
        self.title_label.setText(TEXTS[current_language]["transactions"])
    
    def show_charts(self):
        self.stack.setCurrentWidget(self.charts_widget)
        self.draw_chart(self.current_chart)
        self.title_label.setText(TEXTS[current_language]["charts"])
    
    def show_report(self):
        self.stack.setCurrentWidget(self.report_widget)
        self.update_all()
        self.title_label.setText(TEXTS[current_language]["report"])
    
    def show_currency(self):
        self.stack.setCurrentWidget(self.currency_widget)
        self.update_currency_table()
        self.title_label.setText(TEXTS[current_language]["currency_rates"])
    
    def show_analysis(self):
        self.stack.setCurrentWidget(self.analysis_widget)
        self.update_analysis()
        self.title_label.setText(TEXTS[current_language]["analysis"])
    
    def show_goal(self):
        self.stack.setCurrentWidget(self.goal_widget)
        self.update_all()
        self.title_label.setText(TEXTS[current_language]["goal"])
    
    def show_personality(self):
        self.stack.setCurrentWidget(self.personality_widget)
        self.update_personality_ui()
        self.title_label.setText(TEXTS[current_language]["personality"])
    
    def show_ai_assistant(self):
        self.stack.setCurrentWidget(self.ai_widget)
        self.title_label.setText(f"🤖 {TEXTS[current_language]['ai_assistant']}")
    
    def draw_chart(self, chart_type):
        """Draw the selected chart type."""
        self.current_chart = chart_type
        data = self.db.get_user_financial_data(self.user_id)
        colors = ThemeManager.get_colors()
        
        # Clear existing chart
        while self.chart_container_layout.count():
            child = self.chart_container_layout.takeAt(0)
            if child.widget():
                child.widget().deleteLater()
        
        if chart_type == "comparison":
            chart = AnimatedBarChart()
            chart.set_data(
                [TEXTS[current_language]["total_income"], TEXTS[current_language]["total_expense"], TEXTS[current_language]["monthly_payment"]],
                [data['total_income'], data['total_expense'], data['total_monthly_payment']],
                [colors['success'], colors['danger'], colors['warning']]
            )
            self.chart_container_layout.addWidget(chart)
        elif chart_type == "pie":
            if data['expenses_by_category']:
                cats = list(data['expenses_by_category'].keys())
                vals = list(data['expenses_by_category'].values())
                pie_colors = ["#26a269", "#f39c12", "#e74c3c", "#3498db", "#8e44ad", "#1abc9c", "#e67e22"]
                chart = AnimatedPieChart()
                chart.set_data(cats, vals, pie_colors[:len(cats)])
                self.chart_container_layout.addWidget(chart)
            else:
                lbl = QLabel(TEXTS[current_language]["no_expense_data"])
                lbl.setAlignment(Qt.AlignCenter)
                lbl.setStyleSheet(f"color: {colors['text']}; font-size: 16px;")
                self.chart_container_layout.addWidget(lbl)
        else:  # balance chart
            chart = AnimatedBarChart()
            chart.set_data(
                [TEXTS[current_language]["total_income"], TEXTS[current_language]["total_expense"], 
                 TEXTS[current_language]["monthly_payment"], TEXTS[current_language]["balance"]],
                [data['total_income'], data['total_expense'], data['total_monthly_payment'], data['balance']],
                [colors['success'], colors['danger'], colors['warning'], colors['info']]
            )
            self.chart_container_layout.addWidget(chart)
    
    def refresh_currency(self):
        """Manually refresh currency rates."""
        self.show_toast(f"🔄 {TEXTS[current_language]['refresh_rates']}")
        self.currency_manager.update_rates()
        QTimer.singleShot(1500, self.update_currency_table)
    
    def clear_last_month(self):
        """Clear all data from the previous month."""
        reply = QMessageBox.question(self, TEXTS[current_language]["confirm"], 
            TEXTS[current_language]["confirm_clear"],
            QMessageBox.Yes | QMessageBox.No)
        if reply == QMessageBox.Yes:
            self.db.clear_last_month_data(self.user_id)
            self.update_all()
            self.update_analysis()
            self.show_toast(f"✅ {TEXTS[current_language]['success_clear']}")
    
    def delete_completed_loans(self):
        """Delete all loans that have been fully paid."""
        reply = QMessageBox.question(self, TEXTS[current_language]["confirm"], 
            TEXTS[current_language]["confirm_delete"],
            QMessageBox.Yes | QMessageBox.No)
        if reply == QMessageBox.Yes:
            self.db.delete_completed_loans(self.user_id)
            self.update_all()
            self.update_analysis()
            self.show_toast(f"✅ {TEXTS[current_language]['success_delete']}")
    
    def export_data(self):
        """Export all user data to a JSON file."""
        path, _ = QFileDialog.getSaveFileName(self, TEXTS[current_language]["export_data"], "", "JSON Files (*.json)")
        if path:
            data = self.db.export_user_data(self.user_id)
            with open(path, 'w', encoding='utf-8') as f:
                json.dump(data, f, ensure_ascii=False, indent=2)
            self.show_toast(f"✅ {TEXTS[current_language]['export_success']}")
    
    def set_goal_page(self):
        """Set a new financial goal from the goal page."""
        subject = self.goal_subject_page.text().strip()
        amount_str = self.goal_amount_page.text().strip()
        
        if not subject or not amount_str:
            QMessageBox.warning(self, TEXTS[current_language]["error"], tr3(
                f"{TEXTS[current_language]['goal_subject']} و {TEXTS[current_language]['goal_amount']} را وارد کنید",
                f"Please enter {TEXTS[current_language]['goal_subject']} and {TEXTS[current_language]['goal_amount']}",
                f"请输入{TEXTS[current_language]['goal_subject']}和{TEXTS[current_language]['goal_amount']}"
            ))
            return
        
        try:
            amount = float(amount_str)
            self.db.set_goal(self.user_id, subject, amount)
            self.show_toast(f"✅ {TEXTS[current_language]['set_goal']} " + tr3("با موفقیت انجام شد", "successful", "设置成功"))
            self.goal_subject_page.clear()
            self.goal_amount_page.clear()
            global goal_achieved_notified
            goal_achieved_notified = False
            self.update_all()
        except ValueError:
            QMessageBox.warning(self, TEXTS[current_language]["error"], TEXTS[current_language]["error_amount"])
    
    def show_menu(self):
        """Show the settings menu."""
        menu = QMenu(self)
        
        change_pass_action = QAction(f"🔑 {TEXTS[current_language]['change_password']}", self)
        change_pass_action.triggered.connect(self.change_password)
        menu.addAction(change_pass_action)
        
        about_action = QAction(f"ℹ️ {TEXTS[current_language]['about']}", self)
        about_action.triggered.connect(self.show_about)
        menu.addAction(about_action)
        
        help_action = QAction(f"❓ {TEXTS[current_language]['help']}", self)
        help_action.triggered.connect(self.show_help)
        menu.addAction(help_action)
        
        menu.exec_(self.mapToGlobal(self.sidebar.mapToParent(QPoint(0, 0))))
    
    def change_password(self):
        """Change user password dialog."""
        dialog = QDialog(self)
        dialog.setWindowTitle(TEXTS[current_language]["change_password"])
        dialog.setFixedSize(400, 300)
        layout = QVBoxLayout(dialog)
        
        old_pass = QLineEdit()
        old_pass.setPlaceholderText(TEXTS[current_language]["old_password"])
        old_pass.setEchoMode(QLineEdit.Password)
        layout.addWidget(old_pass)
        
        new_pass = QLineEdit()
        new_pass.setPlaceholderText(TEXTS[current_language]["new_password"])
        new_pass.setEchoMode(QLineEdit.Password)
        layout.addWidget(new_pass)
        
        confirm_pass = QLineEdit()
        confirm_pass.setPlaceholderText(TEXTS[current_language]["confirm_new_password"])
        confirm_pass.setEchoMode(QLineEdit.Password)
        layout.addWidget(confirm_pass)
        
        buttons = QDialogButtonBox(QDialogButtonBox.Ok | QDialogButtonBox.Cancel)
        buttons.accepted.connect(dialog.accept)
        buttons.rejected.connect(dialog.reject)
        layout.addWidget(buttons)
        
        if dialog.exec_() == QDialog.Accepted:
            if new_pass.text() != confirm_pass.text():
                QMessageBox.warning(self, TEXTS[current_language]["error"], TEXTS[current_language]["password_mismatch"])
                return
            if self.db.update_password(self.user_id, old_pass.text(), new_pass.text()):
                QMessageBox.information(self, TEXTS[current_language]["success"], TEXTS[current_language]["password_changed"])
            else:
                QMessageBox.warning(self, TEXTS[current_language]["error"], TEXTS[current_language]["password_error"])
    
    def show_about(self):
        """Show about dialog."""
        QMessageBox.about(self, TEXTS[current_language]["about_title"], TEXTS[current_language]["about_text"])
    
    def show_help(self):
        """Show help dialog."""
        QMessageBox.information(self, TEXTS[current_language]["help_title"], TEXTS[current_language]["help_text"])
    
    def logout(self):
        """Log out the current user."""
        reply = QMessageBox.question(self, TEXTS[current_language]["logout_btn"], 
            tr3("آیا از خروج از حساب کاربری اطمینان دارید؟",
                "Are you sure you want to log out?",
                "确定要退出登录吗？"),
            QMessageBox.Yes | QMessageBox.No)
        if reply == QMessageBox.Yes:
            self.close()
            login = LoginDialog(self.db)
            if login.exec_() == QDialog.Accepted:
                # Reinitialize main window with logged in user
                self.__init__(login.user_id, login.username)
                self.show()
            else:
                sys.exit()
    
    def closeEvent(self, event):
        """Handle window close event."""
        event.accept()
    
    # ---------------------------- UI TEXT UPDATE HELPERS ----------------------------
    def update_transactions_page_texts(self):
        """Update text on transactions page when language changes."""
        # The income/expense/loan cards live inside a QHBoxLayout that was added
        # via addLayout() (not addWidget()), so we must collect QFrame widgets
        # from both possible nesting shapes before relabeling their contents.
        frames = []
        top_layout = self.transactions_widget.layout()
        for i in range(top_layout.count()):
            item = top_layout.itemAt(i)
            if isinstance(item, QHBoxLayout):
                for k in range(item.count()):
                    fw = item.itemAt(k).widget()
                    if isinstance(fw, QFrame):
                        frames.append(fw)
            elif item and item.widget() and isinstance(item.widget(), QFrame):
                frames.append(item.widget())
        
        for frame in frames:
            layout = frame.layout()
            if layout:
                for j in range(layout.count()):
                    w = layout.itemAt(j).widget()
                    if isinstance(w, QLabel):
                        text = w.text()
                        if "درآمد" in text or "Income" in text or "收入" in text:
                            w.setText(TEXTS[current_language]["income_title"])
                        elif "هزینه" in text or "Expense" in text or "支出" in text:
                            w.setText(TEXTS[current_language]["expense_title"])
                        elif "وام" in text or "Loan" in text or "贷款" in text:
                            w.setText(TEXTS[current_language]["loan_title"])
                    elif isinstance(w, QLineEdit):
                        ph = w.placeholderText()
                        if "مبلغ درآمد" in ph or "Income Amount" in ph or "收入金额" in ph:
                            w.setPlaceholderText(TEXTS[current_language]["income_placeholder"])
                        elif "مبلغ هزینه" in ph or "Expense Amount" in ph or "支出金额" in ph:
                            w.setPlaceholderText(TEXTS[current_language]["expense_amount_placeholder"])
                        elif "دسته" in ph or "Category" in ph or "类别" in ph:
                            w.setPlaceholderText(TEXTS[current_language]["expense_category_placeholder"])
                        elif "نام وام" in ph or "Loan Name" in ph or "贷款名称" in ph:
                            w.setPlaceholderText(TEXTS[current_language]["loan_name_placeholder"])
                        elif "مبلغ وام" in ph or "Loan Amount" in ph or "贷款金额" in ph:
                            w.setPlaceholderText(TEXTS[current_language]["loan_amount_placeholder"])
                        elif "قسط ماهانه" in ph or "Monthly Payment" in ph or "还款额" in ph:
                            w.setPlaceholderText(TEXTS[current_language]["monthly_payment_placeholder"])
                        elif "تعداد ماه" in ph or "Remaining Months" in ph or "剩余月数" in ph:
                            w.setPlaceholderText(TEXTS[current_language]["remaining_months_placeholder"])
                        elif "توضیحات" in ph or "Description" in ph or "描述" in ph:
                            w.setPlaceholderText(TEXTS[current_language]["optional_description"])
                    elif isinstance(w, QPushButton):
                        text = w.text()
                        if "ثبت درآمد" in text or "Add Income" in text or "添加收入" in text:
                            w.setText(f"✅ {TEXTS[current_language]['add_income']}")
                        elif "ثبت هزینه" in text or "Add Expense" in text or "添加支出" in text:
                            w.setText(f"❌ {TEXTS[current_language]['add_expense']}")
                        elif "ثبت وام" in text or "Add Loan" in text or "添加贷款" in text:
                            w.setText(f"⚡ {TEXTS[current_language]['add_loan']}")
    
    def update_report_page_texts(self):
        """Update text on report page when language changes."""
        card_titles = [
            (self.lbl_income, "total_income"),
            (self.lbl_expense, "total_expense"),
            (self.lbl_loan, "monthly_payment"),
            (self.lbl_balance, "balance")
        ]
        icons = ["💰", "💸", "🏦", "⚖️"]
        for i, (label, key) in enumerate(card_titles):
            if label and i < len(icons):
                parent = label.parent()
                if parent and parent.layout():
                    title_widget = parent.layout().itemAt(0).widget()
                    if title_widget and isinstance(title_widget, QLabel):
                        title_widget.setText(f"{icons[i]} {TEXTS[current_language][key]}")
        
        # Update management buttons
        for i in range(self.report_widget.layout().count()):
            item = self.report_widget.layout().itemAt(i)
            if item and isinstance(item, QHBoxLayout):
                for j in range(item.count()):
                    w = item.itemAt(j).widget()
                    if isinstance(w, QPushButton):
                        text = w.text()
                        if "پاک کردن" in text or "Clear" in text or "清除" in text:
                            w.setText(f"🗑️ {TEXTS[current_language]['clear_monthly_btn']}")
                        elif "حذف وام" in text or "Delete Loan" in text or "删除已还清贷款" in text:
                            w.setText(f"❌ {TEXTS[current_language]['delete_loan_btn']}")
                        elif "خروجی" in text or "Export" in text or "导出" in text:
                            w.setText(f"📁 {TEXTS[current_language]['export_data']}")
        
        # Update section titles
        for i in range(self.report_widget.layout().count()):
            item = self.report_widget.layout().itemAt(i)
            if item and item.widget() and isinstance(item.widget(), QLabel):
                text = item.widget().text()
                if "جزئیات" in text or "Expense Details" in text or "支出明细" in text:
                    item.widget().setText(f"📋 {TEXTS[current_language]['expense_details']}")
                elif "لیست تراکنش" in text or "Transactions List" in text or "交易列表" in text:
                    item.widget().setText(f"📋 {TEXTS[current_language]['transactions_list']}")
        
        # Update table headers
        headers = [
            TEXTS[current_language]["type"],
            TEXTS[current_language]["amount"],
            f"{TEXTS[current_language]['category']}/{TEXTS[current_language]['description']}",
            TEXTS[current_language]["date"],
            TEXTS[current_language]["actions"]
        ]
        for i, header in enumerate(headers):
            self.transactions_table.setHorizontalHeaderItem(i, QTableWidgetItem(header))
    
    def update_currency_headers(self):
        """Update currency table headers when language changes."""
        headers = [
            TEXTS[current_language]["currency_code"],
            TEXTS[current_language]["currency_name"],
            TEXTS[current_language]["rate_to_usd"],
            TEXTS[current_language]["last_update"]
        ]
        for i, header in enumerate(headers):
            self.currency_table.setHorizontalHeaderItem(i, QTableWidgetItem(header))
        
        # Update refresh button
        top_layout = self.currency_widget.layout()
        for i in range(top_layout.count()):
            item = top_layout.itemAt(i)
            buttons = []
            if isinstance(item, QHBoxLayout):
                for k in range(item.count()):
                    bw = item.itemAt(k).widget()
                    if isinstance(bw, QPushButton):
                        buttons.append(bw)
            elif item and item.widget() and isinstance(item.widget(), QPushButton):
                buttons.append(item.widget())
            for w in buttons:
                if "بروزرسانی" in w.text() or "Refresh" in w.text() or "刷新" in w.text():
                    w.setText(f"🔄 {TEXTS[current_language]['refresh_rates']}")
    
    def update_goal_page_texts(self):
        """Update goal page text when language changes."""
        if not hasattr(self, 'goal_widget') or self.goal_widget is None:
            return
        
        if hasattr(self, 'goal_title_lbl') and self.goal_title_lbl:
            self.goal_title_lbl.setText(f"🎯 {TEXTS[current_language]['goal_title']}")
        
        if hasattr(self, 'goal_form_layout') and self.goal_form_layout:
            subject_label = self.goal_form_layout.labelForField(self.goal_subject_page)
            if subject_label:
                subject_label.setText(f"{TEXTS[current_language]['goal_subject']}:")
            amount_label = self.goal_form_layout.labelForField(self.goal_amount_page)
            if amount_label:
                amount_label.setText(f"{TEXTS[current_language]['goal_amount']}:")
        
        if hasattr(self, 'goal_subject_page') and self.goal_subject_page:
            self.goal_subject_page.setPlaceholderText(TEXTS[current_language]["goal_subject"])
        if hasattr(self, 'goal_amount_page') and self.goal_amount_page:
            self.goal_amount_page.setPlaceholderText(TEXTS[current_language]["goal_amount"])
        
        if hasattr(self, 'goal_set_btn') and self.goal_set_btn:
            self.goal_set_btn.setText(f"🎯 {TEXTS[current_language]['set_goal']}")
    
    def update_analysis(self):
        """Update the financial analysis display."""
        analysis = self.analyzer.analyze_spending(self.user_id)
        self.update_analysis_ui(analysis)

# ---------------------------- LOGIN DIALOG ----------------------------
class LoginDialog(QDialog):
    """Login and signup dialog for user authentication."""
    
    def __init__(self, db):
        super().__init__()
        self.db = db
        self.user_id = None
        self.username = None
        
        self.setWindowTitle(f"{TEXTS[current_language]['login_title']} / {TEXTS[current_language]['signup_title']} - PyCash")
        self.setFixedSize(450, 580)
        self.setModal(True)
        
        if os.path.exists("pycash.png"):
            self.setWindowIcon(QIcon("pycash.png"))
        
        self.apply_style()
        self.init_ui()
    
    def apply_style(self):
        """Apply stylesheet to the login dialog."""
        colors = ThemeManager.get_colors()
        self.setStyleSheet(f"""
            QDialog {{
                background-color: {colors["bg"]};
            }}
            QLabel {{
                color: {colors["text"]};
            }}
            QLineEdit {{
                background-color: {colors["input_bg"]};
                border: 1px solid {colors["border"]};
                border-radius: 14px;
                padding: 12px;
                color: {colors["text"]};
                font-size: 14px;
            }}
            QLineEdit:focus {{
                border: 2px solid {colors["primary"]};
            }}
            QPushButton {{
                background-color: {colors["primary"]};
                border: none;
                border-radius: 14px;
                padding: 12px;
                color: white;
                font-weight: bold;
                font-size: 14px;
            }}
            QPushButton:hover {{
                background-color: {colors["primary_dark"]};
            }}
            QPushButton#cancel {{
                background-color: {colors["danger"]};
            }}
        """)
    
    def init_ui(self):
        """Initialize the login dialog UI."""
        layout = QVBoxLayout()
        layout.setSpacing(20)
        layout.setContentsMargins(50, 50, 50, 50)
        
        # Logo
        if os.path.exists("pycash.png"):
            logo_label = QLabel()
            pixmap = QPixmap("pycash.png")
            scaled_pixmap = pixmap.scaled(80, 80, Qt.KeepAspectRatio, Qt.SmoothTransformation)
            logo_label.setPixmap(scaled_pixmap)
            logo_label.setAlignment(Qt.AlignCenter)
            layout.addWidget(logo_label)
        
        # Title
        title = QLabel("PyCash")
        title.setAlignment(Qt.AlignCenter)
        title.setStyleSheet("font-size: 32px; font-weight: 900; color: #26a269;")
        layout.addWidget(title)
        
        # Subtitle
        self.subtitle = QLabel(TEXTS[current_language]["title"])
        self.subtitle.setAlignment(Qt.AlignCenter)
        self.subtitle.setStyleSheet("font-size: 14px; color: #94a3b8; margin-bottom: 10px;")
        layout.addWidget(self.subtitle)
        
        # Stacked widget for login/signup forms
        self.stack = QStackedWidget()
        
        # ----- Login Widget -----
        self.username_edit = QLineEdit()
        self.username_edit.setPlaceholderText(f"👤 {TEXTS[current_language]['username']}")
        self.password_edit = QLineEdit()
        self.password_edit.setPlaceholderText(f"🔒 {TEXTS[current_language]['password']}")
        self.password_edit.setEchoMode(QLineEdit.Password)
        
        login_widget = QWidget()
        login_layout = QVBoxLayout(login_widget)
        login_layout.setSpacing(15)
        login_layout.addWidget(self.username_edit)
        login_layout.addWidget(self.password_edit)
        
        login_btn = QPushButton(TEXTS[current_language]["login_btn"])
        login_btn.setCursor(Qt.PointingHandCursor)
        login_btn.clicked.connect(self.do_login)
        login_layout.addWidget(login_btn)
        
        to_signup_btn = QPushButton(TEXTS[current_language]["signup_btn"])
        to_signup_btn.setObjectName("cancel")
        to_signup_btn.setCursor(Qt.PointingHandCursor)
        to_signup_btn.clicked.connect(lambda: self.stack.setCurrentIndex(1))
        login_layout.addWidget(to_signup_btn)
        login_layout.addStretch()
        
        # ----- Signup Widget -----
        self.su_username = QLineEdit()
        self.su_username.setPlaceholderText(f"👤 {TEXTS[current_language]['username']}")
        self.su_password = QLineEdit()
        self.su_password.setPlaceholderText(f"🔒 {TEXTS[current_language]['password']}")
        self.su_password.setEchoMode(QLineEdit.Password)
        self.su_confirm = QLineEdit()
        self.su_confirm.setPlaceholderText(f"🔒 {TEXTS[current_language]['confirm_password']}")
        self.su_confirm.setEchoMode(QLineEdit.Password)
        
        signup_widget = QWidget()
        signup_layout = QVBoxLayout(signup_widget)
        signup_layout.setSpacing(15)
        signup_layout.addWidget(self.su_username)
        signup_layout.addWidget(self.su_password)
        signup_layout.addWidget(self.su_confirm)
        
        signup_btn = QPushButton(TEXTS[current_language]["signup_btn"])
        signup_btn.setCursor(Qt.PointingHandCursor)
        signup_btn.clicked.connect(self.do_signup)
        signup_layout.addWidget(signup_btn)
        
        to_login_btn = QPushButton(TEXTS[current_language]["login_btn"])
        to_login_btn.setObjectName("cancel")
        to_login_btn.setCursor(Qt.PointingHandCursor)
        to_login_btn.clicked.connect(lambda: self.stack.setCurrentIndex(0))
        signup_layout.addWidget(to_login_btn)
        signup_layout.addStretch()
        
        self.stack.addWidget(login_widget)
        self.stack.addWidget(signup_widget)
        layout.addWidget(self.stack)
        
        # Language toggle in login dialog
        lang_layout = QHBoxLayout()
        lang_layout.addStretch()
        
        self.login_lang_btn = QPushButton(LANGUAGE_FLAGS[current_language])
        self.login_lang_btn.setFixedSize(40, 40)
        self.login_lang_btn.setCursor(Qt.PointingHandCursor)
        self.login_lang_btn.setToolTip(TEXTS[current_language]["language"])
        self.login_lang_btn.setStyleSheet("border-radius: 20px; font-size: 16px; background-color: transparent;")
        self.login_lang_btn.clicked.connect(self.toggle_login_language)
        lang_layout.addWidget(self.login_lang_btn)
        
        layout.addLayout(lang_layout)
        
        self.setLayout(layout)
    
    def toggle_login_language(self):
        """Cycle between Persian, English and Chinese in the login dialog."""
        global current_language
        next_index = (LANGUAGE_CYCLE.index(current_language) + 1) % len(LANGUAGE_CYCLE)
        current_language = LANGUAGE_CYCLE[next_index]
        self.login_lang_btn.setText(LANGUAGE_FLAGS[current_language])
        
        self.setWindowTitle(f"{TEXTS[current_language]['login_title']} / {TEXTS[current_language]['signup_title']} - PyCash")
        self.subtitle.setText(TEXTS[current_language]["title"])
        
        # Update login form placeholders
        self.username_edit.setPlaceholderText(f"👤 {TEXTS[current_language]['username']}")
        self.password_edit.setPlaceholderText(f"🔒 {TEXTS[current_language]['password']}")
        
        # Update signup form placeholders
        self.su_username.setPlaceholderText(f"👤 {TEXTS[current_language]['username']}")
        self.su_password.setPlaceholderText(f"🔒 {TEXTS[current_language]['password']}")
        self.su_confirm.setPlaceholderText(f"🔒 {TEXTS[current_language]['confirm_password']}")
        
        login_labels = ["ورود", "Login", "登录"]
        signup_labels = ["ثبت‌نام", "Sign Up", "注册"]
        
        # Update button texts in current widget
        for i in range(self.stack.currentWidget().layout().count()):
            w = self.stack.currentWidget().layout().itemAt(i).widget()
            if isinstance(w, QPushButton):
                if w.text() in login_labels + signup_labels:
                    if w.text() in login_labels:
                        w.setText(TEXTS[current_language]["login_btn"])
                    else:
                        w.setText(TEXTS[current_language]["signup_btn"])
        
        # Update button texts in other widget
        other_index = 1 if self.stack.currentIndex() == 0 else 0
        for i in range(self.stack.widget(other_index).layout().count()):
            w = self.stack.widget(other_index).layout().itemAt(i).widget()
            if isinstance(w, QPushButton):
                if w.text() in login_labels + signup_labels:
                    if w.text() in login_labels:
                        w.setText(TEXTS[current_language]["login_btn"])
                    else:
                        w.setText(TEXTS[current_language]["signup_btn"])
    
    def do_login(self):
        """Handle login attempt."""
        username = self.username_edit.text().strip()
        password = self.password_edit.text().strip()
        
        if not username or not password:
            QMessageBox.warning(self, TEXTS[current_language]["error"], tr3(
                f"{TEXTS[current_language]['username']} و {TEXTS[current_language]['password']} را وارد کنید",
                f"Please enter your {TEXTS[current_language]['username'].rstrip(':')} and {TEXTS[current_language]['password'].rstrip(':')}",
                f"请输入{TEXTS[current_language]['username']}和{TEXTS[current_language]['password']}"
            ))
            return
        
        user_id = self.db.authenticate_user(username, password)
        if user_id:
            self.user_id = user_id
            self.username = username
            self.accept()
        else:
            QMessageBox.warning(self, TEXTS[current_language]["error"], TEXTS[current_language]["login_error"])
    
    def do_signup(self):
        """Handle signup attempt."""
        username = self.su_username.text().strip()
        password = self.su_password.text().strip()
        confirm = self.su_confirm.text().strip()
        
        if not username or not password:
            QMessageBox.warning(self, TEXTS[current_language]["error"], tr3(
                "لطفاً همه فیلدها را پر کنید", "Please fill in all fields", "请填写所有字段"
            ))
            return
        if password != confirm:
            QMessageBox.warning(self, TEXTS[current_language]["error"], TEXTS[current_language]["password_mismatch"])
            return
        
        user_id = self.db.create_user(username, password)
        if user_id:
            QMessageBox.information(self, TEXTS[current_language]["success"], TEXTS[current_language]["signup_success"])
            self.stack.setCurrentIndex(0)
            self.username_edit.setText(username)
            self.password_edit.clear()
            self.su_username.clear()
            self.su_password.clear()
            self.su_confirm.clear()
        else:
            QMessageBox.warning(self, TEXTS[current_language]["error"], TEXTS[current_language]["signup_error"])

# ---------------------------- MAIN ENTRY POINT ----------------------------
if __name__ == "__main__":
    # Create Qt application
    app = QApplication(sys.argv)
    app.setFont(load_persian_font())
    
    # Initialize database and show login dialog
    db = DatabaseManager()
    login = LoginDialog(db)
    
    # If login successful, show main window
    if login.exec_() == QDialog.Accepted:
        window = MainWindow(login.user_id, login.username)
        window.show()
        sys.exit(app.exec_())
    else:
        sys.exit()