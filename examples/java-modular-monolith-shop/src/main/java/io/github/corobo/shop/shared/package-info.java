/**
 * Code every module may use: cross-cutting configuration and technical building blocks. It holds no business
 * logic and depends on no module.
 *
 * <p>It is an open module: the others may use any of its sub-packages.
 */
@ApplicationModule(type = ApplicationModule.Type.OPEN)
package io.github.corobo.shop.shared;

import org.springframework.modulith.ApplicationModule;
