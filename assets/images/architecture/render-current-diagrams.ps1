param(
    [string]$OutputDirectory = $PSScriptRoot,
    [switch]$Simple
)

# Editable source for the three current architecture diagrams. Requires Windows System.Drawing.
Add-Type -AssemblyName System.Drawing
$ErrorActionPreference = 'Stop'

function New-Diagram($dark, $title, $subtitle) {
    $script:bitmap = New-Object System.Drawing.Bitmap 1920, 1080
    $script:graphics = [System.Drawing.Graphics]::FromImage($script:bitmap)
    $script:graphics.SmoothingMode = [System.Drawing.Drawing2D.SmoothingMode]::AntiAlias
    $script:graphics.TextRenderingHint = [System.Drawing.Text.TextRenderingHint]::AntiAlias
    if ($dark) {
        $script:background = '#071320'; $script:foreground = '#F1F7FC'
        $script:panel = '#10293A'; $script:border = '#45C9D0'; $script:muted = '#B8D2DF'
        $script:accent = '#D6B2FF'
    } else {
        $script:background = '#FFFFFF'; $script:foreground = '#16314B'
        $script:panel = '#EFF7FA'; $script:border = '#3C718B'; $script:muted = '#35596D'
        $script:accent = '#466F57'
    }
    $script:graphics.Clear([System.Drawing.ColorTranslator]::FromHtml($script:background))
    Text 60 24 1800 54 $title 34 $true $script:foreground
    Text 60 82 1800 45 $subtitle 20 $false $script:muted
}

function Text($x, $y, $w, $h, $value, $size, $bold, $color) {
    $style = if ($bold) { [System.Drawing.FontStyle]::Bold } else { [System.Drawing.FontStyle]::Regular }
    $font = New-Object System.Drawing.Font 'Arial', $size, $style, ([System.Drawing.GraphicsUnit]::Pixel)
    $brush = New-Object System.Drawing.SolidBrush ([System.Drawing.ColorTranslator]::FromHtml($color))
    $format = New-Object System.Drawing.StringFormat
    $format.Alignment = [System.Drawing.StringAlignment]::Center
    $format.LineAlignment = [System.Drawing.StringAlignment]::Center
    $rect = New-Object System.Drawing.RectangleF $x, $y, $w, $h
    $script:graphics.DrawString($value, $font, $brush, $rect, $format)
    $font.Dispose(); $brush.Dispose(); $format.Dispose()
}

function Box($x, $y, $w, $h, $heading, $body) {
    $brush = New-Object System.Drawing.SolidBrush ([System.Drawing.ColorTranslator]::FromHtml($script:panel))
    $pen = New-Object System.Drawing.Pen ([System.Drawing.ColorTranslator]::FromHtml($script:border)), 3
    $script:graphics.FillRectangle($brush, $x, $y, $w, $h)
    $script:graphics.DrawRectangle($pen, $x, $y, $w, $h)
    Text ($x + 8) ($y + 10) ($w - 16) 38 $heading 22 $true $script:foreground
    Text ($x + 12) ($y + 52) ($w - 24) ($h - 60) $body 19 $false $script:foreground
    $brush.Dispose(); $pen.Dispose()
}

function Panel($x, $y, $w, $h, $heading) {
    $pen = New-Object System.Drawing.Pen ([System.Drawing.ColorTranslator]::FromHtml($script:border)), 3
    $script:graphics.DrawRectangle($pen, $x, $y, $w, $h)
    Text ($x + 15) ($y + 10) ($w - 30) 38 $heading 24 $true $script:muted
    $pen.Dispose()
}

function Arrow($x1, $y1, $x2, $y2) {
    $pen = New-Object System.Drawing.Pen ([System.Drawing.ColorTranslator]::FromHtml($script:accent)), 3
    $pen.EndCap = [System.Drawing.Drawing2D.LineCap]::ArrowAnchor
    $script:graphics.DrawLine($pen, $x1, $y1, $x2, $y2)
    $pen.Dispose()
}

function Line($x1, $y1, $x2, $y2) {
    $pen = New-Object System.Drawing.Pen ([System.Drawing.ColorTranslator]::FromHtml($script:accent)), 3
    $script:graphics.DrawLine($pen, $x1, $y1, $x2, $y2)
    $pen.Dispose()
}

function Save-Diagram($name) {
    $script:graphics.Dispose()
    $path = Join-Path $OutputDirectory $name
    $script:bitmap.Save($path, [System.Drawing.Imaging.ImageFormat]::Png)
    $script:bitmap.Dispose()
    Write-Output $path
}

function Draw-Architecture($dark, $name) {
    New-Diagram $dark 'POSTPONEMENT - APPLICATION ARCHITECTURE' 'Current code structure; payment processing is part of the same application'
    Text 35 135 1850 35 'Concurrent HTTP requests are handled by the web container; database work uses pooled connections.' 20 $false $script:muted
    Box 35 205 220 165 'Presentation' "Browser`nJSP, HTML, CSS`nJavaScript and SSE"
    Box 285 205 230 165 'Security' "Spring Security`nfilter chains`nJDBC authentication"
    Box 545 205 275 165 'MVC child' "DispatcherServlet`nMVC, REST and`nwebhook controllers"
    Box 850 205 300 165 'Root services' "Postponement and`npayment workflows`ntransactional methods"
    Box 1180 205 285 165 'Root repositories' "DAO interfaces`nJPA repositories`nHibernate"
    Box 1495 205 380 165 'Relational database' "HikariCP DataSource`nMySQL or PostgreSQL`napplication and payment tables"
    Arrow 255 288 285 288; Arrow 515 288 545 288; Arrow 820 288 850 288
    Arrow 1150 288 1180 288; Arrow 1465 288 1495 288
    Box 545 460 275 145 'Stripe webhooks' "Signature verified`nthen passed to the`npayment service"
    Box 850 460 300 145 'Stripe' "External Checkout,`npayment and refund`nAPI and webhooks"
    Box 1180 460 285 145 'Stripe gateway' "Checkout sessions`nand refunds via`nStripe Java SDK"
    Box 1495 460 380 145 'Other integrations' "JavaMail and Google Drive`nwhere configured"
    Arrow 1100 370 1240 460
    Arrow 1180 535 1150 535
    Arrow 850 535 820 535
    Arrow 680 460 680 370
    Text 40 645 1840 34 'Integrity mechanisms and their limits' 25 $true $script:foreground
    Box 40 700 560 205 'Application workflows' "Selected transactions lock the student row.`nConditional decisions and version checks`nhelp reject conflicting changes."
    Box 680 700 560 205 'Payment and webhook records' "Payment row locks and unique keys exist.`nWebhook event IDs are unique; concurrent`nevent processing is not proven serialized."
    Box 1320 700 560 205 'Important limitations' "Checkout and refund calls lack effective`nStripe idempotency. Payment gating and`nconcurrent workflows need further verification."
    Text 55 955 1810 58 'See the README verification report for evidence, untested paths and known gaps. A success redirect is not payment confirmation.' 20 $false $script:muted
    Save-Diagram $name
}

function Draw-Contexts {
    New-Diagram $false 'POSTPONEMENT - SPRING CONTEXTS AND BEANS' 'ContextLoaderListener creates the Root; DispatcherServlet creates the MVC child'
    Box 35 165 330 155 'HTTP request' "Spring Security filter`nthen DispatcherServlet`nfor MVC requests"
    Box 35 410 330 155 'External Stripe' "Checkout and refunds`nSigned webhook POST`nto MVC controller"
    Box 410 150 700 610 'Root context - parent' "Scans service and repository packages`n`nPostponementService and PaymentService`nStripeGateway and JPA repositories`n`nHikariCP DataSource and EntityManagerFactory`nJpaTransactionManager and TransactionTemplate`nSpring Security, JavaMail and Mail`n`nTransactions are applied to annotated methods.`nJPA uses the shared DataSource."
    Box 1190 150 690 610 'MVC context - child' "Scans controllers package`n`nMVC, REST and Stripe webhook controllers`n`nMVC handler mappings and validation`nView resolver and shared JSP layout`nMultipart resolver and static resources`n`nControllers can use parent services.`nThe parent cannot see child beans."
    Arrow 365 240 410 240
    Line 365 480 385 480; Line 385 480 385 135; Line 385 135 1535 135
    Arrow 1535 135 1535 150
    Arrow 1190 365 1110 365
    Text 1125 305 55 55 'uses' 18 $false $script:muted
    Box 410 820 700 135 'Data and external systems' "MySQL or PostgreSQL via JPA / HikariCP`nStripe, mail and Google Drive where configured"
    Box 1190 820 690 135 'Scope of diagram' "Bean ownership follows the XML configuration.`nRuntime totals are not asserted here."
    Arrow 760 760 760 820
    Text 60 985 1800 45 'The security filter is backed by Root beans. The MVC child inherits access to Root beans, not the reverse.' 20 $false $script:muted
    Save-Diagram 'contexts-current.png'
}

function Draw-SimpleArchitecture($dark, $name) {
    New-Diagram $dark 'POSTPONEMENT - APPLICATION ARCHITECTURE' 'One Spring MVC application, including payment processing'

    Panel 545 175 290 280 'MVC child context'
    Panel 855 175 650 280 'Root application context'
    Box 40 270 210 125 'Browser' "JSP and JavaScript"
    Box 285 270 220 125 'Security filter' "Spring Security"
    Box 565 270 250 125 'Controllers' "MVC, REST`nand webhooks"
    Box 875 270 275 125 'Services' "Applications, payments`nand Stripe gateway"
    Box 1190 270 290 125 'Persistence' "JPA, Hibernate`nand HikariCP"
    Box 1520 270 345 125 'Database' "MySQL or PostgreSQL"
    Arrow 250 332 285 332; Arrow 505 332 565 332; Arrow 815 332 875 332
    Arrow 1150 332 1190 332; Arrow 1480 332 1520 332

    Box 1090 555 310 135 'Stripe' "Checkout, refunds`nand webhooks"
    Arrow 1020 395 1165 555
    Line 1090 623 690 623
    Arrow 690 623 690 395
    Text 730 565 285 38 'Signed webhook' 20 $false $script:muted
    Text 1210 485 300 40 'Checkout and refunds' 20 $false $script:muted

    Box 55 795 860 160 'Transactions and integrity' "JPA transactions, row locks and database constraints`nprovide selected protections."
    Box 1005 795 860 160 'Important limitations' "Payment gating and Stripe idempotency are incomplete.`nThe success redirect is not payment confirmation."
    Text 100 985 1720 45 'See the verification report below for concurrency details, test evidence and known gaps.' 20 $false $script:muted
    Save-Diagram $name
}

function Draw-SimpleContexts {
    New-Diagram $false 'POSTPONEMENT - SPRING CONTEXTS AND BEANS' 'The MVC child can use beans from the Root parent'
    Text 40 145 1840 36 'Request flow' 25 $true $script:foreground
    Box 65 205 255 110 'Browser' 'JSP and JavaScript'
    Box 365 205 255 110 'Security' 'Spring Security'
    Box 665 205 255 110 'Controller' 'MVC or REST'
    Box 965 205 255 110 'Service' 'Business logic'
    Box 1265 205 255 110 'Repository' 'JPA and Hibernate'
    Box 1565 205 290 110 'Database' 'MySQL or PostgreSQL'
    Arrow 320 260 365 260; Arrow 620 260 665 260; Arrow 920 260 965 260
    Arrow 1220 260 1265 260; Arrow 1520 260 1565 260

    Panel 60 395 855 485 'Root WebApplicationContext - parent'
    Box 90 475 370 115 'Services' "Postponement, payment`nand Stripe gateway"
    Box 510 475 370 115 'Repositories' 'Application and payment'
    Box 90 625 370 115 'DataSource and JPA' "HikariCP and`nEntityManagerFactory"
    Box 510 625 370 115 'Shared infrastructure' "JpaTransactionManager,`nsecurity and mail"

    Panel 1005 395 855 485 'MVC WebApplicationContext - child'
    Box 1035 475 370 115 'Controllers' "MVC, REST and`nStripe webhook"
    Box 1455 475 370 115 'MVC handlers' 'Request mappings'
    Box 1035 625 370 115 'View and validation' 'JSP layout and validator'
    Box 1455 625 370 115 'MVC infrastructure' "Multipart handling`nand static resources"
    Arrow 1005 785 915 785
    Text 930 740 65 40 'uses' 18 $false $script:muted
    Text 115 930 1690 60 'Child controllers use Root services. Payment processing remains inside this application.' 22 $false $script:muted
    Save-Diagram 'contexts-simple.png'
}

if ($Simple) {
    Draw-SimpleArchitecture $false 'architecture-simple-light.png'
    Draw-SimpleArchitecture $true 'architecture-simple-dark.png'
    Draw-SimpleContexts
} else {
    Draw-Architecture $false 'architecture-current-light.png'
    Draw-Architecture $true 'architecture-current-dark.png'
    Draw-Contexts
}
