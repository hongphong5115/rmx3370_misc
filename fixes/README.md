# Inverted camera or accelerometer

The original project notes describe an inverted Z axis after a CN (`21615`) to RU (`21619`) conversion. Check the sensor model and conversion history before using that report as a reference.

| Profile | X | Y | Z | Entry version |
| --- | --- | --- | --- | --- |
| [Reference](../stock/icm4x6xa_0_platform.orient.bak) | +x | +y | +z | 0 |
| [Alternative](icm4x6xa_0_platform.orient.fixed) | +x | −y | −z | 1 |

The alternative changes **both Y and Z**. A camera issue in one app alone is weak evidence for a device-wide orientation change. Check rotation and sensor readings in more than one app first.

Keep the original calibration data from the affected phone. The reference file belongs to the project and cannot replace a personal backup. Avoid writing to persistent storage when the sensor ID differs.

[Toolkit overview](../README.md) · [Support](../.github/SUPPORT.md)
