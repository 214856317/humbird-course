# sql 目录说明（按讲次划分）

| 目录 | 文件 | 执行时机 | 幂等 |
|---|---|---|---|
| `1A-03\` | `V1__core_tables.sql` | 1A-03 数据建模课：15 张核心表 | CREATE IF NOT EXISTS，可重跑 |
| `1A-04\` | `seed-1A-04.sql` | 1A-04 结课：zhangsan(1001) 等种子数据 | INSERT IGNORE，可重跑 |
| `1B-01\` | `V2__rbac_tables.sql` + `seed-1B-02.sql` | 1B-01（含原 1B-02 RBAC）：权限两表 + 演示账号 admin/merchant01/rider01 | 幂等，可重跑 |
| `1B-02\` | `V3__store_rider_link.sql` | 1B-02 预置：门店绑定商家账号 + 骑手单 rider_id | **非幂等，只跑一次**（ALTER） |
| `1B-02\` | `seed-1B-02-preview.sql` | 1B-02 预置：3 家门店/分类/SPU/SKU/地址 | 幂等，可重跑 |

一键检查+补跑（判断哪些没执行，缺哪个跑哪个，V3 按列存在性特判）：

```powershell
pwsh -File D:\Course\humbird-course\sql\check-and-run.ps1
```

注意：`V1` 改表结构会以最新文件为准，重复执行靠 `IF NOT EXISTS` 跳过；`V3` 是唯一非幂等脚本，脚本已做列检查防重复。
