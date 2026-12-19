package com.chloros.usermanagement.web;

import com.chloros.usermanagement.model.Customer;
import com.chloros.usermanagement.repository.CustomerRepository;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
public class CustomerController {

    private final CustomerRepository customers;

    public CustomerController(CustomerRepository customers) {
        this.customers = customers;
    }

    @GetMapping("/customers")
    public String list(Model model) {
        model.addAttribute("customers", customers.findAll());
        return "customers";
    }

    @PostMapping("/customers/add")
    public String add(
            @RequestParam(required = false) String name,
            @RequestParam(required = false) String email,
            @RequestParam(required = false) String phone,
            @RequestParam(required = false) String address,
            RedirectAttributes redirectAttributes) {
        if (name == null || name.isBlank() || email == null || email.isBlank()) {
            redirectAttributes.addFlashAttribute("error", "Name and email are required!");
            return "redirect:/customers";
        }
        if (customers.existsByEmail(email)) {
            redirectAttributes.addFlashAttribute("warning", "Customer with this email already exists!");
            return "redirect:/customers";
        }
        Customer customer = new Customer();
        customer.setName(name);
        customer.setEmail(email);
        customer.setPhone(phone);
        customer.setAddress(address);
        customers.save(customer);
        redirectAttributes.addFlashAttribute("success", "Customer " + name + " added successfully!");
        return "redirect:/customers";
    }

    @PostMapping("/customers/edit/{customerId}")
    public String edit(
            @PathVariable Long customerId,
            @RequestParam String name,
            @RequestParam String email,
            @RequestParam(required = false) String phone,
            @RequestParam(required = false) String address,
            RedirectAttributes redirectAttributes) {
        Customer customer = customers.findById(customerId).orElseThrow();
        customer.setName(name);
        customer.setEmail(email);
        customer.setPhone(phone);
        customer.setAddress(address);
        try {
            customers.save(customer);
            redirectAttributes.addFlashAttribute("success", "Customer updated successfully!");
        } catch (Exception ex) {
            redirectAttributes.addFlashAttribute("error", "Error updating customer.");
        }
        return "redirect:/customers";
    }

    @PostMapping("/customers/delete/{customerId}")
    public String delete(@PathVariable Long customerId, RedirectAttributes redirectAttributes) {
        customers.deleteById(customerId);
        redirectAttributes.addFlashAttribute("success", "Customer deleted successfully!");
        return "redirect:/customers";
    }
}
