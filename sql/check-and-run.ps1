# check-and-run.ps1 — 检查每个脚本是否已执行，缺哪个补哪个（1B-02 预置，2026-12-01）
# 用法: powershell -ExecutionPolicy Bypass -File D:\Course\humbird-course\sql\check-and-run.ps1
# 说明: V1/V2/seed 均幂等，重复跑无害；唯一非幂等的 V3 按列存在性特判，不会重复 ALTER。
# 注意: 不能用 $ErrorActionPreference='Stop'——PS5.1 把 mysql 的 stderr 警告当错误记录，会中断脚本。
$ErrorActionPreference = 'Continue'
$root = $PSScriptRoot
$MYSQL = 'docker exec -i humbird-mysql mysql -uroot -proot123 humbird'

function Db([string]$sql) { Invoke-Expression "$MYSQL -e `"$sql`"" 2>$null }
function HasRows([string]$sql) { @(Db $sql).Count -gt 0 }
function HasTable($t) { HasRows "SHOW TABLES LIKE '$t';" }
function HasColumn($table, $col) { HasRows "SHOW COLUMNS FROM $table LIKE '$col';" }
function RunFile($path) {
    Write-Host "RUN  $path" -ForegroundColor Yellow
    # 关键：用 cmd 的 < 重定向传文件原始字节。PS5.1 管道给外部程序默认按 ASCII 编码，中文会变 ???。
    cmd /c "docker exec -i humbird-mysql mysql -uroot -proot123 --default-character-set=utf8mb4 humbird < `"$path`""
    if ($LASTEXITCODE -ne 0) { Write-Host "FAIL $path (exit=$LASTEXITCODE)" -ForegroundColor Red; exit 1 }
}

Write-Host '== 1A-03 V1__core_tables.sql（15 张核心表）=='
if (HasTable 'humbird_user') { Write-Host 'SKIP 已执行（humbird_user 在）' -ForegroundColor Green }
else { RunFile "$root\1A-03\V1__core_tables.sql" }

Write-Host '== 1A-04 seed-1A-04.sql（zhangsan 等）=='
if (HasRows 'SELECT id FROM humbird_user WHERE id = 1001;') { Write-Host 'SKIP 已执行（用户 1001 在）' -ForegroundColor Green }
else { RunFile "$root\1A-04\seed-1A-04.sql" }

Write-Host '== 1B-01 V2__rbac_tables.sql（RBAC 两表）=='
if (HasTable 'humbird_role') { Write-Host 'SKIP 已执行（humbird_role 在）' -ForegroundColor Green }
else { RunFile "$root\1B-01\V2__rbac_tables.sql" }

Write-Host '== 1B-01 seed-1B-01-rbac.sql（admin/merchant01/rider01 + 授角色）=='
if (HasRows 'SELECT id FROM humbird_user WHERE id = 9001;') { Write-Host 'SKIP 已执行（admin 9001 在）' -ForegroundColor Green }
else { RunFile "$root\1B-01\seed-1B-01-rbac.sql" }

Write-Host '== 1B-02 V3__store_rider_link.sql（绑定列，非幂等→按列特判）=='
$mHas = HasColumn 'humbird_merchant' 'user_id'
$dHas = HasColumn 'delivery_order' 'rider_id'
if ($mHas -and $dHas) {
    Write-Host 'SKIP 已执行（两列都在）' -ForegroundColor Green
} elseif (-not $mHas) {
    RunFile "$root\1B-02\V3__store_rider_link.sql"
} else {
    Write-Host 'RUN  V3 剩余部分（merchant.user_id 已在，补 delivery_order.rider_id）' -ForegroundColor Yellow
    Db "ALTER TABLE delivery_order ADD COLUMN rider_id BIGINT NULL COMMENT 'rider who grabbed (humbird_user.id)' AFTER order_id;"
    Db 'UPDATE humbird_merchant SET user_id = 9002 WHERE id = 8001;'
}

Write-Host '== 1B-02 seed-1B-02-preview.sql（门店/商品/地址/规格三维数据）=='
# 幂等键不能只看门店 8001：老版种子先跑过时门店已在，但后加的规格数据（attr_key 等）会永远被跳过。
# 全文件都是 INSERT IGNORE，多跑无害——按最关键的 attr_key 8401 判断。
if ((HasRows 'SELECT id FROM humbird_merchant WHERE id = 8001;') -and (HasRows 'SELECT id FROM attr_key WHERE id = 8401;')) {
    Write-Host 'SKIP 已执行（门店 8001 与规格维度 8401 都在）' -ForegroundColor Green
}
else { RunFile "$root\1B-02\seed-1B-02-preview.sql" }

Write-Host '== 1B-02 老库补列：orders.pay_time（CREATE TABLE IF NOT EXISTS 不会给老表加列）=='
if (HasColumn 'orders' 'pay_time') {
    Write-Host 'SKIP 已执行（orders.pay_time 在）' -ForegroundColor Green
} else {
    Db "ALTER TABLE orders ADD COLUMN pay_time DATETIME NULL COMMENT '支付时间' AFTER status;"
    Write-Host '补列完成：orders.pay_time' -ForegroundColor Yellow
}

Write-Host '== 1B-02 老库补列：order_state_log.remark / operator_id（同理，老表演进补列）=='
if (-not (HasColumn 'order_state_log' 'remark')) {
    Db "ALTER TABLE order_state_log ADD COLUMN remark VARCHAR(128) DEFAULT NULL COMMENT '备注（如：用户超时未支付，系统自动取消）' AFTER operator_id;"
    Write-Host '补列完成：order_state_log.remark' -ForegroundColor Yellow
} else { Write-Host 'SKIP 已执行（order_state_log.remark 在）' -ForegroundColor Green }
if (-not (HasColumn 'order_state_log' 'operator_id')) {
    Db "ALTER TABLE order_state_log ADD COLUMN operator_id BIGINT NOT NULL DEFAULT 0 AFTER operator_type;"
    Write-Host '补列完成：order_state_log.operator_id' -ForegroundColor Yellow
} else { Write-Host 'SKIP 已执行（order_state_log.operator_id 在）' -ForegroundColor Green }

Write-Host ''
Write-Host '检查完成：缺的已补跑，在的已跳过。' -ForegroundColor Cyan
