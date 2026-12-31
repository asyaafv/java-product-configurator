# Marigold R200 specification

The Marigold line is fictional. Every part, limit and price here is made up.

This document is the source of the rule data. After changing it, rebuild the data file:

    python tools/spec_to_rules.py

## Product

| ID | Name | Base price |
|---|---|---|
| R200 | Marigold R200 | $1,450.00 |

## Categories

| ID | One | Many |
|---|---|---|
| processors | processor | processors |
| memory | memory module | memory modules |
| drives | drive | drives |
| adapters | adapter | adapters |
| power | power supply | power supplies |
| cooling | cooling option | cooling options |

## Parts

| ID | Category | One | Many | Price |
|---|---|---|---|---|
| CPU-16 | processors | 16-core processor | 16-core processors | $1,180.00 |
| CPU-32 | processors | 32-core processor | 32-core processors | $2,940.00 |
| MEM-32 | memory | 32 GB memory module | 32 GB memory modules | $165.00 |
| MEM-64 | memory | 64 GB memory module | 64 GB memory modules | $310.00 |
| SSD-2 | drives | 2 TB drive | 2 TB drives | $240.00 |
| SSD-8 | drives | 8 TB drive | 8 TB drives | $890.00 |
| NET-10 | adapters | 10 Gb network adapter | 10 Gb network adapters | $210.00 |
| NET-100 | adapters | 100 Gb network adapter | 100 Gb network adapters | $760.00 |
| CTRL-1 | adapters | storage controller | storage controllers | $420.00 |
| PSU-800 | power | 800 W power supply | 800 W power supplies | $190.00 |
| PSU-1600 | power | 1600 W power supply | 1600 W power supplies | $330.00 |
| FAN-HA | cooling | high-airflow fan kit | high-airflow fan kits | $95.00 |

## Rules

> A rule that ends in "; add ..." lets the configurator add the missing parts itself.
> If the customer already picked a part from the needed category, it adds more of that one.
> Otherwise it adds the part named here.
>
> Order matters when parts are added. Specific needs go before general ones.

1. At least 1 processor.
2. At most 2 processors.
3. At least 1 memory module.
4. At most 16 memory modules.
5. At most 8 drives.
6. At most 4 adapters.
7. 1 or more 32-core processors need at least 1 1600 W power supply; add 1600 W power supply.
8. At least 1 power supply; add 800 W power supply.
9. 2 or more processors need at least 2 power supplies; add 800 W power supply.
10. At most 2 power supplies.
11. 1 or more 8 TB drives need at least 1 storage controller; add storage controller.
12. 1 or more storage controllers need at least 1 high-airflow fan kit; add high-airflow fan kit.
13. 1 or more 100 Gb network adapters need at least 1 high-airflow fan kit; add high-airflow fan kit.
14. At most 1 high-airflow fan kit.
15. 32 GB memory modules cannot be combined with 64 GB memory modules.
16. 800 W power supplies cannot be combined with 1600 W power supplies.
