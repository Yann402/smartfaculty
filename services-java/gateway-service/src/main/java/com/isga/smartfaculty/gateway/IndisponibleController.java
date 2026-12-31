package com.isga.smartfaculty.gateway;

import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.isga.smartfaculty.gateway.commun.MetierException;

import io.swagger.v3.oas.annotations.Hidden;

/** Repli du Circuit Breaker : une erreur claire, jamais une fausse réussite. */
@Hidden
@RestController
public class IndisponibleController {

	@RequestMapping("/indisponible")
	void indisponible() {
		throw MetierException.indisponible("SERVICE_INDISPONIBLE",
				"Le service demandé est momentanément indisponible, réessayez plus tard.");
	}
}
